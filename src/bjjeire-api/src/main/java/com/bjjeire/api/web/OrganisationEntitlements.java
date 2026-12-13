package com.bjjeire.api.web;

import com.bjjeire.api.config.EntitlementProperties;
import java.util.LinkedHashSet;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * The features the organisation's plan includes. The set is configuration until the control plane sends it (ADR-0032).
 * Tests replace it for one case and {@link #reset()} restores the configured set.
 */
@Component
public class OrganisationEntitlements {
    private final Set<String> configured;
    private volatile Set<String> current;

    /**
     * Binds the configured list.
     *
     * @param properties comma-separated wire names
     */
    @Autowired
    public OrganisationEntitlements(EntitlementProperties properties) {
        this(parse(properties.entitlements()));
    }

    private OrganisationEntitlements(Set<String> entitledWireNames) {
        this.configured = Set.copyOf(entitledWireNames);
        this.current = this.configured;
    }

    /**
     * An entitlement set for a unit test, with nothing to reset back to except itself.
     *
     * @param entitledWireNames wire names the plan includes
     * @return a set those names entitle
     */
    public static OrganisationEntitlements of(Set<String> entitledWireNames) {
        return new OrganisationEntitlements(entitledWireNames);
    }

    /**
     * Parses a comma-separated list. Blanks are dropped, so an empty value is an empty set.
     *
     * @param raw configured value
     * @return wire names
     */
    public static Set<String> parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return Set.of();
        }
        LinkedHashSet<String> names = new LinkedHashSet<>();
        for (String part : raw.split(",")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                names.add(trimmed);
            }
        }
        return Set.copyOf(names);
    }

    /**
     * Tells whether the plan includes a flag.
     *
     * @param flag catalogue flag
     * @return true when the wire name is entitled
     */
    public boolean includes(FeatureFlag flag) {
        return current.contains(flag.wireName());
    }

    /**
     * Replaces the set for a test. The next {@link #reset()} restores configuration.
     *
     * @param entitledWireNames wire names
     */
    public void replace(Set<String> entitledWireNames) {
        this.current = Set.copyOf(entitledWireNames);
    }

    /** Restores the configured set. */
    public void reset() {
        this.current = configured;
    }
}
