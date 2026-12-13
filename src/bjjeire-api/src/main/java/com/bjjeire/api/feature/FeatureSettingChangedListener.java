package com.bjjeire.api.feature;

import com.bjjeire.api.web.FeatureFlagService;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/** Drops this instance's flag cache when a switch changes. Idempotent: evicting twice is the same as once. */
@Component
@RequiredArgsConstructor
public class FeatureSettingChangedListener {
    private final FeatureFlagService featureFlags;

    /** @param event the feature that changed */
    @ApplicationModuleListener
    public void onFeatureSettingChanged(FeatureSettingChanged event) {
        featureFlags.evict();
    }
}
