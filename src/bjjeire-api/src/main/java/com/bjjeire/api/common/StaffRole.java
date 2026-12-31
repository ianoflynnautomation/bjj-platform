package com.bjjeire.api.common;

/**
 * A staff login's role (spec 007 FR-001a, ADR-0024). Shared because the security configuration, the staff feature and
 * every feature that scopes by location read it.
 */
public enum StaffRole {
    OWNER,
    MANAGER,
    COACH,
    FRONT_DESK;

    /** Prefix of every staff role authority. */
    public static final String AUTHORITY_PREFIX = "STAFF_";

    /** Granted to every staff token, whatever its role. */
    public static final String STAFF_AUTHORITY = "ROLE_STAFF";

    /** Added to a support token, next to the owner's role (FR-006). */
    public static final String SUPPORT_AUTHORITY = AUTHORITY_PREFIX + "SUPPORT";

    /** The authority this role is granted as, such as {@code STAFF_FRONT_DESK}. */
    public String authority() {
        return AUTHORITY_PREFIX + name();
    }

    /** Whether this role covers every location: only the owner does (FR-001). */
    public boolean everyLocation() {
        return this == OWNER;
    }

    /**
     * Whether this role may see athletes' personal details, and what a sign-up or an order took in money and into which
     * account (FR-001b).
     */
    public boolean seesPersonalDetails() {
        return this == OWNER || this == MANAGER;
    }
}
