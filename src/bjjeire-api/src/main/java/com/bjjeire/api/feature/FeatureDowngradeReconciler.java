package com.bjjeire.api.feature;

import com.bjjeire.api.web.FeatureCatalogue;
import com.bjjeire.api.web.FeatureFlag;
import com.bjjeire.api.web.FeatureFlagService;
import com.bjjeire.api.web.OrganisationEntitlements;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * When a plan no longer includes a feature that is still switched on, reads stay available for 30 days and then the
 * feature is off. The documents underneath are kept.
 */
@Component
@RequiredArgsConstructor
public class FeatureDowngradeReconciler implements ApplicationRunner {
    /** How long a withdrawn feature stays readable. */
    public static final Duration WINDOW = Duration.ofDays(30);

    private final FeatureSettingRepository repository;
    private final OrganisationEntitlements entitlements;
    private final FeatureFlagService featureFlags;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    @Override
    public void run(ApplicationArguments args) {
        reconcile();
    }

    /** Reconciles against the entitlements currently configured. */
    public void reconcile() {
        reconcile(entitledNames());
    }

    /**
     * Reconciles against an explicit set. Tests use this to withdraw one feature without a second Spring context.
     *
     * @param entitledWireNames wire names the plan includes
     */
    public void reconcile(Set<String> entitledWireNames) {
        for (FeatureSetting setting : repository.findAll()) {
            reconcileOne(setting, entitledWireNames);
        }
        featureFlags.evict();
    }

    private void reconcileOne(FeatureSetting setting, Set<String> entitled) {
        if (entitled.contains(setting.getFeature())) {
            clearWindow(setting);
            return;
        }
        if (setting.getScope() == null || "off".equals(setting.getScope())) {
            return;
        }
        openOrCloseWindow(setting);
    }

    private void openOrCloseWindow(FeatureSetting setting) {
        Instant until = setting.getReadOnlyUntil();
        if (until == null) {
            setting.setReadOnlyUntil(clock.instant().plus(WINDOW));
            save(setting);
            return;
        }
        if (!clock.instant().isBefore(until)) {
            setting.setScope("off");
            setting.setLocationIds(List.of());
            setting.setReadOnlyUntil(null);
            save(setting);
        }
    }

    private void clearWindow(FeatureSetting setting) {
        if (setting.getReadOnlyUntil() == null) {
            return;
        }
        setting.setReadOnlyUntil(null);
        save(setting);
    }

    private void save(FeatureSetting setting) {
        long version = setting.getVersion() == null ? 0L : setting.getVersion();
        setting.setVersion(version + 1);
        setting.setUpdatedAt(clock.instant());
        setting.setUpdatedBy("system");
        repository.save(setting);
        events.publishEvent(new FeatureSettingChanged(setting.getFeature()));
    }

    private Set<String> entitledNames() {
        Set<String> names = new LinkedHashSet<>();
        for (String name : FeatureCatalogue.storedWireNames()) {
            FeatureFlag.fromWire(name).filter(entitlements::includes).ifPresent(flag -> names.add(flag.wireName()));
        }
        return names;
    }
}
