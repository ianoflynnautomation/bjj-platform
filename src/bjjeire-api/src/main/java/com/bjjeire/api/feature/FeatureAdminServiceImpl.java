package com.bjjeire.api.feature;

import com.bjjeire.api.audit.AuditAction;
import com.bjjeire.api.audit.AuditRecorder;
import com.bjjeire.api.web.ApiProblems;
import com.bjjeire.api.web.FeatureCatalogue;
import com.bjjeire.api.web.FeatureFlag;
import com.bjjeire.api.web.FeatureFlagService;
import com.bjjeire.api.web.FeatureResolution;
import com.bjjeire.api.web.OpenLocations;
import com.bjjeire.api.web.OrganisationEntitlements;
import com.bjjeire.api.web.ProblemTypes;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

/** Owner switches, presets and the downgrade rules that sit on the same documents. */
@Service
@RequiredArgsConstructor
public class FeatureAdminServiceImpl implements FeatureAdminService {
    private final FeatureSettingRepository repository;
    private final FeatureSettingStore store;
    private final OrganisationEntitlements entitlements;
    private final OpenLocations openLocations;
    private final FeatureOffImpactRegistry impacts;
    private final FeatureFlagService featureFlags;
    private final AuditRecorder auditRecorder;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    @Override
    public List<FeatureSettingView> list() {
        Map<String, FeatureSetting> stored = byFeature();
        List<FeatureSettingView> rows = new ArrayList<>();
        for (FeatureCatalogue.PageRow row : FeatureCatalogue.pageRows()) {
            rows.add(view(row, stored));
        }
        return List.copyOf(rows);
    }

    @Override
    public FeatureSettingView update(String feature, UpdateFeatureCommand command) {
        String storedName = storedFeature(feature);
        FeatureScope scope = parseScope(storedName, command.scope());
        List<String> locationIds = locationIds(scope, command.locationIds());
        FeatureSetting current = repository.findByFeature(storedName).orElse(null);
        requireVersion(current, command.version());
        requireStillWritable(current);
        requireEntitled(storedName, scope);
        requireDependencies(storedName, scope.wire(), locationIds);
        requireImpact(storedName, current, scope.wire(), locationIds, command.confirmImpact());
        FeatureSetting saved = save(
                storedName,
                scope.wire(),
                locationIds,
                agent(current, command.agent()),
                command.version(),
                readOnlyUntil(current, scope.wire()));
        changed(storedName);
        return view(new FeatureCatalogue.PageRow(storedName, null), Map.of(storedName, saved));
    }

    @Override
    public PresetResult applyPreset(ApplyPresetCommand command) {
        Map<String, FeatureSetting> stored = byFeature();
        FeaturePresets.Plan plan = FeaturePresets.plan(command.preset(), settingsFrom(stored), entitledNames());
        refuseUnusable(plan);
        requireChangesWritable(plan.changes(), stored);
        Map<String, FeatureResolution.Setting> projected = project(settingsFrom(stored), plan.changes());
        requireProjected(projected);
        List<FeatureImpact> impact = impactsOf(plan.changes(), stored);
        if (Boolean.TRUE.equals(command.dryRun())) {
            return new PresetResult(true, plan.changes(), impact);
        }
        requireConfirm(impact, command.confirmImpact());
        apply(plan.changes(), stored);
        return new PresetResult(false, plan.changes(), impact);
    }

    private void refuseUnusable(FeaturePresets.Plan plan) {
        if (plan.unknownPreset()) {
            throw ApiProblems.validation("Preset", "Choose essentials or complete.", "INVALID_PRESET");
        }
        if (plan.notEntitled() != null) {
            throw ApiProblems.conflict(
                    ProblemTypes.FEATURE_NOT_ENTITLED,
                    plan.notEntitled() + " is not included in this organisation's plan.");
        }
    }

    private void apply(List<FeatureChange> changes, Map<String, FeatureSetting> stored) {
        for (FeatureChange change : changes) {
            FeatureSetting current = stored.get(change.feature());
            long version = current == null || current.getVersion() == null ? 0L : current.getVersion();
            save(
                    change.feature(),
                    change.scope(),
                    change.locationIds(),
                    current != null && current.isAgent(),
                    version,
                    readOnlyUntil(current, change.scope()));
            changed(change.feature());
        }
    }

    private FeatureSetting save(
            String feature,
            String scope,
            List<String> locationIds,
            boolean agent,
            long version,
            Instant readOnlyUntil) {
        if (version == 0L) {
            return store.create(feature, scope, locationIds, agent, readOnlyUntil);
        }
        return store.replace(feature, scope, locationIds, agent, version, readOnlyUntil);
    }

    private void changed(String feature) {
        auditRecorder.record(AuditAction.FeatureSwitched, "FeatureSetting", feature, 1);
        events.publishEvent(new FeatureSettingChanged(feature));
        featureFlags.evict();
    }

    private String storedFeature(String feature) {
        if (FeatureCatalogue.followsGym(feature)) {
            throw ApiProblems.validation("Feature", "Switch Gym to change " + feature + ".", "FOLLOWS_GYM");
        }
        FeatureFlag flag = FeatureFlag.fromWire(feature).orElseThrow(ApiProblems::notFound);
        if (!flag.organisationSwitch()) {
            throw ApiProblems.notFound();
        }
        return flag.wireName();
    }

    private FeatureScope parseScope(String feature, String scopeWire) {
        FeatureScope scope = FeatureScope.fromWire(scopeWire)
                .orElseThrow(() -> ApiProblems.validation(
                        "Scope", "Choose off, allLocations or chosenLocations.", "INVALID_SCOPE"));
        FeatureFlag flag = FeatureFlag.fromWire(feature).orElseThrow(ApiProblems::notFound);
        if (FeatureCatalogue.insights(flag) && scope == FeatureScope.CHOSEN_LOCATIONS) {
            throw ApiProblems.validation(
                    "Scope", "Insights features are on for the whole organisation or off.", "INVALID_SCOPE");
        }
        return scope;
    }

    private List<String> locationIds(FeatureScope scope, List<String> requested) {
        if (scope != FeatureScope.CHOSEN_LOCATIONS) {
            return List.of();
        }
        if (requested == null || requested.isEmpty()) {
            throw ApiProblems.validation("LocationIds", "Choose at least one open location.", "INVALID_LOCATIONS");
        }
        for (String id : requested) {
            if (!openLocations.isOpen(id)) {
                throw ApiProblems.validation("LocationIds", "Every location must be open.", "INVALID_LOCATIONS");
            }
        }
        return List.copyOf(requested);
    }

    private void requireVersion(FeatureSetting current, long expected) {
        long actual = current == null || current.getVersion() == null ? 0L : current.getVersion();
        if (actual != expected) {
            throw ApiProblems.conflict(ProblemTypes.CONFLICT, FeatureSettingStore.STALE);
        }
    }

    /**
     * A withdrawn feature stays readable for 30 days. An owner write in that window, including switching it off, would
     * end the export early, so it is refused and the document is left as it is.
     */
    private void requireStillWritable(FeatureSetting current) {
        if (current == null || current.getReadOnlyUntil() == null) {
            return;
        }
        if (clock.instant().isBefore(current.getReadOnlyUntil())) {
            throw ApiProblems.conflict(
                    ProblemTypes.FEATURE_READ_ONLY,
                    current.getFeature() + " is read-only until this organisation's plan includes it again.");
        }
    }

    private void requireChangesWritable(List<FeatureChange> changes, Map<String, FeatureSetting> stored) {
        for (FeatureChange change : changes) {
            requireStillWritable(stored.get(change.feature()));
        }
    }

    private void requireEntitled(String feature, FeatureScope scope) {
        if (scope == FeatureScope.OFF) {
            return;
        }
        FeatureFlag flag = FeatureFlag.fromWire(feature).orElseThrow(ApiProblems::notFound);
        if (!entitlements.includes(flag)) {
            throw ApiProblems.conflict(
                    ProblemTypes.FEATURE_NOT_ENTITLED, feature + " is not included in this organisation's plan.");
        }
    }

    private void requireDependencies(String feature, String scope, List<String> locationIds) {
        FeatureFlag flag = FeatureFlag.fromWire(feature).orElseThrow(ApiProblems::notFound);
        List<String> missing = FeatureResolution.missing(
                flag,
                scope,
                locationIds,
                settingsFrom(byFeature()),
                entitlements::includes,
                openIds(),
                clock.instant());
        if (!missing.isEmpty()) {
            throw ApiProblems.conflict(
                    ProblemTypes.FEATURE_NEEDS,
                    feature + " needs " + String.join(", ", missing) + ".",
                    Map.of("missing", missing));
        }
    }

    private void requireImpact(
            String feature, FeatureSetting current, String scope, List<String> locationIds, Boolean confirm) {
        if (!FeatureNarrowing.narrows(asSetting(current), scope, locationIds)) {
            return;
        }
        List<String> impact = impacts.impactOf(feature, scope, locationIds);
        if (impact.isEmpty() || Boolean.TRUE.equals(confirm)) {
            return;
        }
        throw ApiProblems.conflict(
                ProblemTypes.FEATURE_OFF_IMPACT,
                feature + " has something that stops until you confirm.",
                Map.of("impact", impact));
    }

    private void requireProjected(Map<String, FeatureResolution.Setting> projected) {
        for (FeatureFlag flag : FeatureFlag.values()) {
            refuseIfUnmet(flag, projected);
        }
    }

    private void refuseIfUnmet(FeatureFlag flag, Map<String, FeatureResolution.Setting> projected) {
        if (!flag.organisationSwitch()) {
            return;
        }
        FeatureResolution.Setting setting = projected.getOrDefault(flag.wireName(), FeatureResolution.Setting.off());
        if ("off".equals(setting.scope())) {
            return;
        }
        List<String> missing = FeatureResolution.missing(
                flag,
                setting.scope(),
                setting.locationIds(),
                projected,
                entitlements::includes,
                openIds(),
                clock.instant());
        if (!missing.isEmpty()) {
            throw ApiProblems.conflict(
                    ProblemTypes.FEATURE_NEEDS,
                    flag.wireName() + " needs " + String.join(", ", missing) + ".",
                    Map.of("missing", missing));
        }
    }

    private void requireConfirm(List<FeatureImpact> impact, Boolean confirm) {
        if (impact.isEmpty() || Boolean.TRUE.equals(confirm)) {
            return;
        }
        List<String> sentences = new ArrayList<>();
        for (FeatureImpact one : impact) {
            sentences.addAll(one.impact());
        }
        throw ApiProblems.conflict(
                ProblemTypes.FEATURE_OFF_IMPACT,
                "Switching these features off has something that stops until you confirm.",
                Map.of("impact", List.copyOf(sentences)));
    }

    private List<FeatureImpact> impactsOf(List<FeatureChange> changes, Map<String, FeatureSetting> stored) {
        List<FeatureImpact> found = new ArrayList<>();
        for (FeatureChange change : changes) {
            addImpact(found, change, stored.get(change.feature()));
        }
        return List.copyOf(found);
    }

    private void addImpact(List<FeatureImpact> found, FeatureChange change, FeatureSetting current) {
        if (!FeatureNarrowing.narrows(asSetting(current), change.scope(), change.locationIds())) {
            return;
        }
        List<String> impact = impacts.impactOf(change.feature(), change.scope(), change.locationIds());
        if (!impact.isEmpty()) {
            found.add(new FeatureImpact(change.feature(), impact));
        }
    }

    private Map<String, FeatureResolution.Setting> project(
            Map<String, FeatureResolution.Setting> current, List<FeatureChange> changes) {
        Map<String, FeatureResolution.Setting> projected = new HashMap<>(current);
        for (FeatureChange change : changes) {
            FeatureResolution.Setting existing =
                    current.getOrDefault(change.feature(), FeatureResolution.Setting.off());
            projected.put(
                    change.feature(),
                    new FeatureResolution.Setting(change.scope(), change.locationIds(), existing.readOnlyUntil()));
        }
        return projected;
    }

    private FeatureSettingView view(FeatureCatalogue.PageRow row, Map<String, FeatureSetting> stored) {
        String source = row.follows() == null ? row.feature() : row.follows();
        FeatureSetting setting = stored.get(source);
        FeatureFlag flag = FeatureFlag.fromWire(source).orElseThrow(ApiProblems::notFound);
        return new FeatureSettingView(
                row.feature(),
                row.feature(),
                entitlements.includes(flag),
                scopeOf(setting),
                idsOf(setting),
                row.follows() == null && setting != null && setting.isAgent(),
                row.follows() == null ? FeatureCatalogue.declaredNeeds(flag) : List.of(),
                row.follows(),
                setting == null ? null : setting.getReadOnlyUntil(),
                versionOf(setting));
    }

    private static String scopeOf(FeatureSetting setting) {
        return setting == null || setting.getScope() == null ? "off" : setting.getScope();
    }

    private static List<String> idsOf(FeatureSetting setting) {
        return setting == null || setting.getLocationIds() == null ? List.of() : setting.getLocationIds();
    }

    private static long versionOf(FeatureSetting setting) {
        return setting == null || setting.getVersion() == null ? 0L : setting.getVersion();
    }

    private static boolean agent(FeatureSetting current, Boolean requested) {
        if (requested != null) {
            return requested;
        }
        return current != null && current.isAgent();
    }

    private static Instant readOnlyUntil(FeatureSetting current, String scope) {
        if ("off".equals(scope) || current == null) {
            return null;
        }
        return current.getReadOnlyUntil();
    }

    private static FeatureResolution.Setting asSetting(FeatureSetting current) {
        if (current == null) {
            return FeatureResolution.Setting.off();
        }
        return new FeatureResolution.Setting(current.getScope(), current.getLocationIds(), current.getReadOnlyUntil());
    }

    private Map<String, FeatureSetting> byFeature() {
        Map<String, FeatureSetting> stored = new HashMap<>();
        for (FeatureSetting setting : repository.findAll()) {
            stored.put(setting.getFeature(), setting);
        }
        return stored;
    }

    private Map<String, FeatureResolution.Setting> settingsFrom(Map<String, FeatureSetting> stored) {
        Map<String, FeatureResolution.Setting> settings = new HashMap<>();
        for (FeatureSetting setting : stored.values()) {
            settings.put(setting.getFeature(), asSetting(setting));
        }
        return settings;
    }

    private Set<String> entitledNames() {
        Set<String> names = new LinkedHashSet<>();
        for (String name : FeatureCatalogue.storedWireNames()) {
            FeatureFlag flag = FeatureFlag.fromWire(name).orElseThrow(ApiProblems::notFound);
            if (entitlements.includes(flag)) {
                names.add(name);
            }
        }
        return names;
    }

    private Set<String> openIds() {
        return Set.copyOf(openLocations.ids());
    }
}
