package com.bjjeire.api.feature;

import com.bjjeire.api.web.FeatureCatalogue;
import com.bjjeire.api.web.FeatureFlag;
import com.bjjeire.api.web.FeatureResolution;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Essentials and Complete. The plan is pure: applying it is the service's job, so a dry run cannot write. Presets do
 * not change the agent switch.
 */
public final class FeaturePresets {
    /**
     * @param changes switches that would differ
     * @param notEntitled an Essentials feature the plan does not include, or null
     * @param unknownPreset true when the name is not essentials or complete
     */
    public record Plan(List<FeatureChange> changes, String notEntitled, boolean unknownPreset) {}

    private FeaturePresets() {}

    /**
     * @param preset {@code essentials} or {@code complete}
     * @param current stored switches
     * @param entitled wire names the plan includes
     * @return the change list, or why it cannot be planned
     */
    public static Plan plan(String preset, Map<String, FeatureResolution.Setting> current, Set<String> entitled) {
        if (!"essentials".equals(preset) && !"complete".equals(preset)) {
            return new Plan(List.of(), null, true);
        }
        if ("essentials".equals(preset)) {
            String blocked = unentitledEssential(entitled);
            if (blocked != null) {
                return new Plan(List.of(), blocked, false);
            }
        }
        return new Plan(changes("essentials".equals(preset), current, entitled), null, false);
    }

    private static String unentitledEssential(Set<String> entitled) {
        for (String feature : FeatureCatalogue.ESSENTIALS) {
            if (!entitled.contains(feature)) {
                return feature;
            }
        }
        return null;
    }

    private static List<FeatureChange> changes(
            boolean essentials, Map<String, FeatureResolution.Setting> current, Set<String> entitled) {
        List<FeatureChange> changes = new ArrayList<>();
        for (FeatureFlag flag : FeatureFlag.values()) {
            if (skip(flag, essentials, entitled)) {
                continue;
            }
            addIfDifferent(changes, current, flag.wireName(), targetScope(essentials, flag));
        }
        return List.copyOf(changes);
    }

    private static boolean skip(FeatureFlag flag, boolean essentials, Set<String> entitled) {
        if (!flag.organisationSwitch()) {
            return true;
        }
        return !essentials && !entitled.contains(flag.wireName());
    }

    private static String targetScope(boolean essentials, FeatureFlag flag) {
        if (essentials && !FeatureCatalogue.ESSENTIALS.contains(flag.wireName())) {
            return "off";
        }
        return "allLocations";
    }

    private static void addIfDifferent(
            List<FeatureChange> changes,
            Map<String, FeatureResolution.Setting> current,
            String feature,
            String target) {
        FeatureResolution.Setting now = current.getOrDefault(feature, FeatureResolution.Setting.off());
        if (!target.equals(now.scope()) || !now.locationIds().isEmpty()) {
            changes.add(new FeatureChange(feature, target, List.of()));
        }
    }
}
