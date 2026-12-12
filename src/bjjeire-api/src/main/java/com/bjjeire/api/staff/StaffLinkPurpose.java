package com.bjjeire.api.staff;

import java.time.Duration;

/** Why a one-time link was mailed, and how long it works (specs/database-contracts/staff-link.md). */
public enum StaffLinkPurpose {
    INVITE(Duration.ofDays(7)),
    SIGN_IN(Duration.ofMinutes(15)),
    /** Lasts until the support grant ends; the duration here is unused. */
    SUPPORT(Duration.ZERO);

    private final Duration lifetime;

    StaffLinkPurpose(Duration lifetime) {
        this.lifetime = lifetime;
    }

    public Duration lifetime() {
        return lifetime;
    }
}
