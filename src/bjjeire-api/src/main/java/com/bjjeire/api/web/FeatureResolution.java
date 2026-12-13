package com.bjjeire.api.web;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Decides whether a stored flag is on. A feature is on at a location when the plan includes it (or its downgrade window
 * is still open), the owner's scope covers that location, and every feature it needs is on there. With no location, the
 * answer is whether it is on at any open location.
 */
public final class FeatureResolution {
    /** Stored scope, without the entitlement. */
    public record Setting(String scope, List<String> locationIds, Instant readOnlyUntil) {
        public Setting {
            scope = scope == null ? "off" : scope;
            locationIds = locationIds == null ? List.of() : List.copyOf(locationIds);
        }

        /**
         * A switch that has never been saved.
         *
         * @return scope off
         */
        public static Setting off() {
            return new Setting("off", List.of(), null);
        }
    }

    private FeatureResolution() {}

    /**
     * Tells whether the flag is on.
     *
     * @param flag catalogue flag
     * @param locationId a location, or null for "any location"
     * @param settings stored switches by wire name
     * @param entitled plan membership
     * @param openIds open locations
     * @param now clock
     * @return true when the flag is on for that question
     */
    public static boolean enabled(
            FeatureFlag flag,
            String locationId,
            Map<String, Setting> settings,
            Predicate<FeatureFlag> entitled,
            Set<String> openIds,
            Instant now) {
        return enabled(flag, locationId, settings, entitled, openIds, now, new HashSet<>());
    }

    /**
     * Names the owner is shown for dependencies that are not on for a proposed scope.
     *
     * @param flag the flag being switched
     * @param scope proposed scope
     * @param locationIds proposed locations
     * @param settings stored switches, not including this proposal
     * @param entitled plan membership
     * @param openIds open locations
     * @param now clock
     * @return display names, empty when nothing is missing
     */
    public static List<String> missing(
            FeatureFlag flag,
            String scope,
            List<String> locationIds,
            Map<String, Setting> settings,
            Predicate<FeatureFlag> entitled,
            Set<String> openIds,
            Instant now) {
        if ("off".equals(scope) || dependencies(flag).isEmpty()) {
            return List.of();
        }
        List<String> names = new ArrayList<>();
        List<FeatureFlag> deps = FeatureCatalogue.dependencies(flag);
        List<String> declared = FeatureCatalogue.declaredNeeds(flag);
        for (int i = 0; i < deps.size(); i++) {
            if (dependencyMissing(flag, deps.get(i), scope, locationIds, settings, entitled, openIds, now)) {
                names.add(declared.get(i));
            }
        }
        return List.copyOf(names);
    }

    /**
     * Tells whether the switch is on only because a withdrawn entitlement still has its read-only window.
     *
     * @param flag catalogue flag
     * @param setting stored switch
     * @param entitled plan membership
     * @param now clock
     * @return true during the window
     */
    public static boolean readOnly(FeatureFlag flag, Setting setting, Predicate<FeatureFlag> entitled, Instant now) {
        return !entitled.test(flag) && inReadOnlyWindow(setting, now);
    }

    private static boolean enabled(
            FeatureFlag flag,
            String locationId,
            Map<String, Setting> settings,
            Predicate<FeatureFlag> entitled,
            Set<String> openIds,
            Instant now,
            Set<FeatureFlag> visiting) {
        if (!visiting.add(flag)) {
            return false;
        }
        Setting setting = settings.getOrDefault(flag.wireName(), Setting.off());
        if (!countsAsEntitled(flag, setting, entitled, now) || "off".equals(setting.scope())) {
            visiting.remove(flag);
            return false;
        }
        boolean on = locationId == null
                ? enabledAnywhere(flag, setting, settings, entitled, openIds, now, visiting)
                : covers(setting, locationId, openIds)
                        && dependenciesHold(flag, locationId, settings, entitled, openIds, now, visiting);
        visiting.remove(flag);
        return on;
    }

    private static boolean enabledAnywhere(
            FeatureFlag flag,
            Setting setting,
            Map<String, Setting> settings,
            Predicate<FeatureFlag> entitled,
            Set<String> openIds,
            Instant now,
            Set<FeatureFlag> visiting) {
        if ("allLocations".equals(setting.scope())) {
            return allLocationsAnywhere(flag, settings, entitled, openIds, now, visiting);
        }
        if (!"chosenLocations".equals(setting.scope())) {
            return false;
        }
        for (String id : setting.locationIds()) {
            if (openIds.contains(id) && dependenciesHold(flag, id, settings, entitled, openIds, now, visiting)) {
                return true;
            }
        }
        return false;
    }

    private static boolean allLocationsAnywhere(
            FeatureFlag flag,
            Map<String, Setting> settings,
            Predicate<FeatureFlag> entitled,
            Set<String> openIds,
            Instant now,
            Set<FeatureFlag> visiting) {
        if (FeatureCatalogue.insights(flag) || openIds.isEmpty()) {
            return dependenciesHold(flag, null, settings, entitled, openIds, now, visiting);
        }
        for (String id : openIds) {
            if (dependenciesHold(flag, id, settings, entitled, openIds, now, visiting)) {
                return true;
            }
        }
        return false;
    }

    private static boolean dependenciesHold(
            FeatureFlag flag,
            String locationId,
            Map<String, Setting> settings,
            Predicate<FeatureFlag> entitled,
            Set<String> openIds,
            Instant now,
            Set<FeatureFlag> visiting) {
        String where = FeatureCatalogue.insights(flag) ? null : locationId;
        for (FeatureFlag dependency : dependencies(flag)) {
            if (!enabled(dependency, where, settings, entitled, openIds, now, visiting)) {
                return false;
            }
        }
        return true;
    }

    private static boolean dependencyMissing(
            FeatureFlag flag,
            FeatureFlag dependency,
            String scope,
            List<String> locationIds,
            Map<String, Setting> settings,
            Predicate<FeatureFlag> entitled,
            Set<String> openIds,
            Instant now) {
        if (FeatureCatalogue.insights(flag)) {
            return !enabled(dependency, null, settings, entitled, openIds, now);
        }
        if ("allLocations".equals(scope)) {
            return missingAtAllLocations(dependency, settings, entitled, openIds, now);
        }
        for (String id : locationIds) {
            if (!enabled(dependency, id, settings, entitled, openIds, now)) {
                return true;
            }
        }
        return false;
    }

    private static boolean missingAtAllLocations(
            FeatureFlag dependency,
            Map<String, Setting> settings,
            Predicate<FeatureFlag> entitled,
            Set<String> openIds,
            Instant now) {
        if (openIds.isEmpty()) {
            return !enabled(dependency, null, settings, entitled, openIds, now);
        }
        for (String id : openIds) {
            if (!enabled(dependency, id, settings, entitled, openIds, now)) {
                return true;
            }
        }
        return false;
    }

    private static boolean covers(Setting setting, String locationId, Set<String> openIds) {
        if ("allLocations".equals(setting.scope())) {
            return true;
        }
        return "chosenLocations".equals(setting.scope())
                && setting.locationIds().contains(locationId)
                && openIds.contains(locationId);
    }

    private static boolean countsAsEntitled(
            FeatureFlag flag, Setting setting, Predicate<FeatureFlag> entitled, Instant now) {
        return entitled.test(flag) || inReadOnlyWindow(setting, now);
    }

    private static boolean inReadOnlyWindow(Setting setting, Instant now) {
        Instant until = setting.readOnlyUntil();
        return until != null && now.isBefore(until) && !"off".equals(setting.scope());
    }

    private static List<FeatureFlag> dependencies(FeatureFlag flag) {
        return FeatureCatalogue.dependencies(flag);
    }
}
