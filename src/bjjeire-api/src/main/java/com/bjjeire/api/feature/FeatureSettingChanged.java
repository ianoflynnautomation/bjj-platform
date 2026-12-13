package com.bjjeire.api.feature;

/**
 * A feature switch changed. Carries the wire name only, so a listener can drop its cache (ADR-0017).
 *
 * @param feature wire name
 */
public record FeatureSettingChanged(String feature) {}
