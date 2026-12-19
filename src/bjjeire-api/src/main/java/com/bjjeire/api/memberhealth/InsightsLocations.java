package com.bjjeire.api.memberhealth;

import com.bjjeire.api.web.FeatureFlag;
import com.bjjeire.api.web.FeatureFlagService;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Where member insights applies: open locations where Member insights is on and Attendance, which owns the check-ins
 * the labels read, is on there too. Member insights is switched for the whole organisation, so it alone would also
 * cover a location without check-ins and label everyone there drifting.
 */
final class InsightsLocations {

    private InsightsLocations() {}

    static Set<String> of(FeatureFlagService featureFlags) {
        Set<String> on = new TreeSet<>();
        for (Map.Entry<String, Map<String, Boolean>> location :
                featureFlags.locations().entrySet()) {
            Map<String, Boolean> flags = location.getValue();
            if (Boolean.TRUE.equals(flags.get(FeatureFlag.MEMBER_INSIGHTS.wireName()))
                    && Boolean.TRUE.equals(flags.get(FeatureFlag.ATTENDANCE.wireName()))) {
                on.add(location.getKey());
            }
        }
        return on;
    }
}
