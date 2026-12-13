package com.bjjeire.api.web;

/** How a feature gate should treat one flag. */
public enum FeatureAccess {
    /** The feature is on. Writes continue to authentication. */
    OPEN,
    /** The feature is off everywhere. The route does not exist. */
    ABSENT,
    /** Entitlement was withdrawn and the read-only window is still open. Reads continue; writes are refused. */
    READ_ONLY
}
