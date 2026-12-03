package com.bjjeire.api.account;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * What the organiser sees of an account found by its email (#7030): basic details, competitor details, sign-ups and
 * linked orders. Read-only: no route changes an account's details (FR-030).
 *
 * @param id the account id, for {@code DELETE /api/v1/account/admin/{id}}
 * @param email the verified email
 * @param competitorDetails null until the holder gives them
 * @param lastSignInAt the holder's last signed-in request, to the day
 * @param signUps every sign-up the account holds, newest first
 * @param orders its linked orders, newest first
 */
public record AdminAccountDto(
        String id,
        String email,
        String firstName,
        String lastName,
        CompetitorDetailsDto competitorDetails,
        Instant createdAt,
        Instant lastSignInAt,
        List<AdminAccountSignUpDto> signUps,
        List<AdminAccountOrderDto> orders) {

    /**
     * One competition sign-up.
     *
     * @param competitionName null when the competition can no longer be found
     * @param status as the sign-up stores it: {@code AWAITING_PAYMENT}, {@code CONFIRMED}, {@code CANCELLED},
     *     {@code EXPIRED}
     */
    public record AdminAccountSignUpDto(
            String id, String competitionId, String competitionName, LocalDate competitionDate, String status) {}

    /**
     * One linked merch order.
     *
     * @param status the order's status: {@code AWAITING_PAYMENT}, {@code CONFIRMED}, {@code DISPATCHED},
     *     {@code EXPIRED}, {@code REFUNDED}
     */
    public record AdminAccountOrderDto(
            String id, String number, Instant createdAt, String status, int totalCents, String currency) {}
}
