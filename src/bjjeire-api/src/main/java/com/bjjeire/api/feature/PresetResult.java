package com.bjjeire.api.feature;

import java.util.List;

/**
 * The change list for a preset, and anything that stops the features it would switch off.
 *
 * @param dryRun true when nothing was written
 * @param changes switches that differ
 * @param impacts warnings for the switches that narrow
 */
public record PresetResult(boolean dryRun, List<FeatureChange> changes, List<FeatureImpact> impacts) {}
