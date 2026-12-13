package com.bjjeire.api.feature;

import java.util.List;

/** The owner's feature switches. */
public interface FeatureAdminService {
    /** @return every Gym and Insights row, Members and Timetable included */
    List<FeatureSettingView> list();

    /**
     * @param feature wire name, including Members and Timetable
     * @param command the new scope
     * @return the row after the write
     */
    FeatureSettingView update(String feature, UpdateFeatureCommand command);

    /**
     * @param command essentials or complete, preview or apply
     * @return the change list
     */
    PresetResult applyPreset(ApplyPresetCommand command);
}
