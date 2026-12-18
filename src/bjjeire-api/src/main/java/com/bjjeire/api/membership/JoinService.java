package com.bjjeire.api.membership;

/** Joining online with Billing on (spec 010 slice S6). */
public interface JoinService {
    /**
     * @param athleteId the signed-in account, or null for a guest
     * @return the payer, members and memberships stored, and the hosted page to save a method on
     */
    JoinResultDto join(JoinCommand command, String athleteId);
}
