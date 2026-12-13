package com.bjjeire.api.web;

import org.springframework.stereotype.Component;

/** {@link FeatureGuard} over {@link FeatureFlagService}. */
@Component
public class FeatureGuardImpl implements FeatureGuard {
    private final FeatureFlagService featureFlags;

    /** @param featureFlags catalogue */
    public FeatureGuardImpl(FeatureFlagService featureFlags) {
        this.featureFlags = featureFlags;
    }

    @Override
    public void require(FeatureFlag flag, String locationId) {
        if (!featureFlags.isEnabled(flag, FeatureFlagContext.at(locationId))) {
            throw ApiProblems.notFound();
        }
    }
}
