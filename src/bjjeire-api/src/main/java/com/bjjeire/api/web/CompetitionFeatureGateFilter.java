package com.bjjeire.api.web;

import com.bjjeire.api.common.ApiRoutes;
import tools.jackson.databind.ObjectMapper;

/**
 * Answers 404 for every competition and registration route while the {@code Competitions} flag is off (ADR-0013).
 *
 * <p>Not a component: {@code SecurityConfig} places it ahead of authentication, so a switched-off feature looks absent
 * to every caller instead of asking for a token.
 */
public final class CompetitionFeatureGateFilter extends FeatureGateFilter {
    static final String DETAIL = "The competitions feature is not available.";

    public CompetitionFeatureGateFilter(FeatureFlagService featureFlags, ObjectMapper objectMapper) {
        super(featureFlags, objectMapper, FeatureFlag.COMPETITIONS, ApiRoutes::isCompetitionFeaturePath, DETAIL);
    }
}
