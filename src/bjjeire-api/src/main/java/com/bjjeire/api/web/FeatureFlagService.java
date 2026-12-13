package com.bjjeire.api.web;

import java.util.Map;

/**
 * Evaluates catalogue feature flags.
 *
 * <p>Competitions and merch are deployment toggles. Gym and Insights flags are the organisation's entitlements plus the
 * owner's switches, cached for 30 seconds on each instance (ADR-0032). Callers depend on this type.
 */
public interface FeatureFlagService {
    /**
     * Evaluates one flag.
     *
     * <p>A deployment flag ignores the location. An organisation flag with no location is on when it is on at any open
     * location. A missing flag is off.
     *
     * @param flag catalogue flag
     * @param context who, and optionally where; never logged
     * @return {@code true} when the flag is on
     */
    boolean isEnabled(FeatureFlag flag, FeatureFlagContext context);

    /**
     * How a gate should treat the flag when the caller has not named a location. On anywhere is
     * {@link FeatureAccess#OPEN}. On only because of a downgrade window is {@link FeatureAccess#READ_ONLY}.
     *
     * @param flag catalogue flag
     * @return the gate decision
     */
    FeatureAccess access(FeatureFlag flag);

    /**
     * Returns the anonymous snapshot for {@code GET /api/v1/featureflag}.
     *
     * <p>Each boolean is "on at any location". The response stays free of a subject key.
     *
     * @return wire name to boolean, in catalogue order; unmodifiable
     */
    Map<String, Boolean> frontendFlags();

    /**
     * Returns each open location's organisation flags for {@code GET /api/v1/featureflag/locations}.
     *
     * @return location id to wire name to boolean
     */
    Map<String, Map<String, Boolean>> locations();

    /** Drops this instance's cached switches so the next read sees a write. */
    void evict();
}
