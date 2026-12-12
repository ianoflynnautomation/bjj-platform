package com.bjjeire.api.staff;

/** Where a staff login stands (specs/database-contracts/staff-login.md). */
public enum StaffLoginState {
    /** Invited, link not yet redeemed. Cannot sign in except through that link. */
    INVITED,
    ACTIVE,
    /** Removed by an owner. Cannot sign in or refresh; restored only by a new invitation. */
    REMOVED
}
