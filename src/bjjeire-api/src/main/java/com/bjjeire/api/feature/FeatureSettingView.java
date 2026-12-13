package com.bjjeire.api.feature;

import java.time.Instant;
import java.util.List;

/**
 * One row of the features page. Members and Timetable follow Gym: {@code follows} is {@code Gym} and the rest of the
 * row mirrors that switch.
 */
public record FeatureSettingView(
        String feature,
        String descriptionKey,
        boolean entitled,
        String scope,
        List<String> locationIds,
        boolean agent,
        List<String> needs,
        String follows,
        Instant readOnlyUntil,
        long version) {}
