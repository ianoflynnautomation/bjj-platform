package com.bjjeire.api.audit;

import java.time.Instant;

public interface AuditInfoProvider {
    Instant currentInstant();

    String currentUser();

    String correlationId();

    /** The acting staff login, or null when no staff member is acting (spec 007 slice 5). */
    default String staffLoginId() {
        return null;
    }

    /** The support grant the caller acts under, or null (FR-006). */
    default String supportGrantId() {
        return null;
    }
}
