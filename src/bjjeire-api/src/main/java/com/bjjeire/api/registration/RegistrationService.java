package com.bjjeire.api.registration;

import com.bjjeire.api.account.AccountIdentity;
import java.util.List;

/** Use cases for signing up, paying and the lists built from sign-ups (User Story 3). */
public interface RegistrationService {
    /**
     * Lists the divisions of a published competition the caller may enter (FR-016).
     *
     * @param caller the signed-in account holder
     * @param competitionId competition id
     * @return eligible divisions in the competition's order, possibly empty
     * @throws org.springframework.web.server.ResponseStatusException 404 for an unknown or draft competition; 409
     *     {@code registration-not-open}, {@code profile-incomplete} or {@code under-18}
     */
    java.util.List<com.bjjeire.api.bjjeirecompetition.DivisionDto> getEligibleDivisions(
            AccountIdentity caller, String competitionId);

    /**
     * Starts a sign-up: checks it, takes a place, and opens a Checkout page for the competition's fee.
     *
     * @param caller the signed-in competitor
     * @param command the competition, the division and both consents
     * @return where to pay
     * @throws org.springframework.web.server.ResponseStatusException 404 for an unknown or draft competition or a
     *     division it lacks; 409 {@code registration-not-open}, {@code profile-incomplete}, {@code under-18},
     *     {@code not-eligible}, {@code competition-full}, {@code already-registered} or {@code too-many-unpaid}; 502
     *     {@code payment-unavailable}, with the place given back
     */
    RegistrationCheckoutDto create(AccountIdentity caller, CreateRegistrationCommand command);

    /**
     * Returns the open Checkout page of the caller's unpaid sign-up again, for a competitor who left it.
     *
     * @param caller the signed-in competitor
     * @param registrationId the sign-up
     * @return the same page and hold
     * @throws org.springframework.web.server.ResponseStatusException 404 unknown; 403 another competitor's; 409
     *     {@code hold-expired} once the hold ended or the sign-up is no longer awaiting payment
     */
    RegistrationCheckoutDto resumeCheckout(AccountIdentity caller, String registrationId);

    /**
     * Lists the caller's sign-ups, newest first.
     *
     * @param caller the signed-in competitor
     * @return every sign-up of the caller, empty without a profile
     */
    List<RegistrationDto> getOwn(AccountIdentity caller);

    /**
     * Lists the confirmed competitors of a public competition by division.
     *
     * @param competitionId competition id
     * @return one entry per division in the competition's order
     * @throws org.springframework.web.server.ResponseStatusException 404 for an unknown or draft competition
     */
    List<DivisionCompetitorsDto> getListedCompetitors(String competitionId);

    /**
     * Stripe reports a Checkout Session paid. Confirms the sign-up, or, when its hold had lapsed and no place is left,
     * refunds it in full (research R5). Safe to repeat.
     *
     * @param registrationId the session's {@code client_reference_id}
     * @param checkoutSessionId the session
     * @param paymentIntentId the payment, for a refund
     */
    void onCheckoutPaid(String registrationId, String checkoutSessionId, String paymentIntentId);

    /**
     * Stripe reports a Checkout Session expired unpaid. Ends the sign-up and gives its place back. Safe to repeat.
     *
     * @param registrationId the session's {@code client_reference_id}
     * @param checkoutSessionId the session
     */
    void onCheckoutExpired(String registrationId, String checkoutSessionId);

    /**
     * Ends every unpaid hold that has lapsed and gives its place back exactly once, however many instances run it.
     *
     * @return how many sign-ups were expired by this call
     */
    int expireLapsedHolds();

    /**
     * Ends every unpaid hold of a competition now and gives its places back, for a competition being cancelled. A
     * payment that still arrives is then a late payment, refunded because the competition has no place to give
     * (research R5).
     *
     * @param competitionId the competition
     * @return how many holds were ended
     */
    int endHolds(String competitionId);

    /**
     * The competitor moves their confirmed sign-up to another division they are eligible for, at no charge, while
     * registration is open (FR-028).
     *
     * @return the sign-up as it is now
     * @throws org.springframework.web.server.ResponseStatusException 404 unknown sign-up or division; 403 another
     *     competitor's; 409 {@code registration-closed}, {@code not-eligible}, {@code already-registered}, or when it
     *     is not confirmed
     */
    RegistrationDto changeOwnDivision(AccountIdentity caller, String registrationId, ChangeDivisionCommand command);
}
