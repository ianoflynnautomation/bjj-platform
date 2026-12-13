package com.bjjeire.api.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Which Gym and Insights features this organisation's plan includes (ADR-0032).
 *
 * <p>A comma-separated list of wire names from {@code BJJPLATFORM_ENTITLEMENTS}. Empty means none: every organisation
 * switch fails closed. Competitions and merch are not entitlements.
 *
 * @param entitlements raw comma-separated wire names; blank when unset
 */
@ConfigurationProperties(prefix = "bjj-platform")
public record EntitlementProperties(String entitlements) {
    public EntitlementProperties {
        if (entitlements == null) {
            entitlements = "";
        }
    }
}
