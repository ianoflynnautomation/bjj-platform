package com.bjjeire.api.web;

import com.bjjeire.api.common.ApiRoutes;
import tools.jackson.databind.ObjectMapper;

/**
 * Answers 404 for one Gym or Insights family while that feature is off everywhere, and 409 for a write during a
 * downgrade's read-only window. {@code SecurityConfig} places one of these ahead of authentication for each family.
 */
public final class OrganisationFeatureGateFilter extends FeatureGateFilter {
    private final String family;

    /**
     * @param featureFlags catalogue
     * @param objectMapper problem writer
     * @param gate the family
     */
    public OrganisationFeatureGateFilter(
            FeatureFlagService featureFlags, ObjectMapper objectMapper, OrganisationFeatureGate gate) {
        super(
                featureFlags,
                objectMapper,
                gate.flag(),
                uri -> ApiRoutes.matchesAny(uri, gate.prefixes()),
                gate.detail());
        this.family = gate.flag().wireName();
    }

    /**
     * {@link org.springframework.web.filter.OncePerRequestFilter} keys its already-filtered attribute on the class.
     * Every family shares this class, so the name includes the wire name. Otherwise only the first gate runs.
     */
    @Override
    protected String getAlreadyFilteredAttributeName() {
        return super.getAlreadyFilteredAttributeName() + "." + family;
    }
}
