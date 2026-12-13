package com.bjjeire.api.feature;

import java.util.List;

/**
 * One switch a preset would change.
 *
 * @param feature wire name
 * @param scope the scope it would take
 * @param locationIds locations for {@code chosenLocations}; empty otherwise
 */
public record FeatureChange(String feature, String scope, List<String> locationIds) {}
