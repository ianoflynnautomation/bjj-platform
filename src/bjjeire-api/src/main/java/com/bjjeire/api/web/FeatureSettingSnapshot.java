package com.bjjeire.api.web;

import java.time.Instant;
import java.util.List;

/**
 * One stored switch, as the flag service reads it. Entitlement is not stored.
 *
 * @param feature wire name
 * @param scope {@code off}, {@code allLocations} or {@code chosenLocations}
 * @param locationIds open locations when the scope is {@code chosenLocations}
 * @param readOnlyUntil end of the downgrade window, or null
 */
public record FeatureSettingSnapshot(String feature, String scope, List<String> locationIds, Instant readOnlyUntil) {}
