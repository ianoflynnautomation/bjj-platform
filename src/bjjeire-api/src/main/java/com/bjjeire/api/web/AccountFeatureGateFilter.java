package com.bjjeire.api.web;

import com.bjjeire.api.common.ApiRoutes;
import java.util.Set;
import tools.jackson.databind.ObjectMapper;

/**
 * Answers 404 for every account route while both {@code BjjEireCompetitions} and {@code Merch} are off (#7001,
 * ADR-0019). The account serves both features, so either one on keeps it.
 *
 * <p>Not a component: {@code SecurityConfig} places it ahead of authentication, so a switched-off account looks absent
 * to every caller instead of asking for a token.
 */
public final class AccountFeatureGateFilter extends FeatureGateFilter {
    static final String DETAIL = "BJJ Éire accounts are not available.";

    public AccountFeatureGateFilter(FeatureFlagService featureFlags, ObjectMapper objectMapper) {
        super(
                featureFlags,
                objectMapper,
                Set.of(FeatureFlag.BJJEIRE_COMPETITIONS, FeatureFlag.MERCH),
                ApiRoutes::isAccountFeaturePath,
                DETAIL);
    }
}
