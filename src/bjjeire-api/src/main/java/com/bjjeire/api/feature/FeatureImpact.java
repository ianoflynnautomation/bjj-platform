package com.bjjeire.api.feature;

import java.util.List;

/**
 * What stops an owner switching a feature off, until they confirm.
 *
 * @param feature wire name
 * @param impact sentences
 */
public record FeatureImpact(String feature, List<String> impact) {}
