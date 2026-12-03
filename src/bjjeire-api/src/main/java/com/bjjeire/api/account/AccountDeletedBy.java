package com.bjjeire.api.account;

/** Who deleted an account (FR-026). Stored on {@link DeletedAccount} and recorded as the audit actor. */
public enum AccountDeletedBy {
    /** The holder, from their account (#7022). */
    SELF,
    /** The organiser, on the holder's request (#7031). */
    ORGANISER,
    /** The inactivity sweep, 30 days after its warning (#7034). */
    INACTIVITY
}
