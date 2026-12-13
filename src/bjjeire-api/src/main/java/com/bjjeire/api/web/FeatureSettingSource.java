package com.bjjeire.api.web;

import java.util.List;

/** Loads the organisation's stored switches. The feature package implements it. */
@FunctionalInterface
public interface FeatureSettingSource {
    /**
     * Returns every stored switch.
     *
     * @return snapshots; never null
     */
    List<FeatureSettingSnapshot> load();
}
