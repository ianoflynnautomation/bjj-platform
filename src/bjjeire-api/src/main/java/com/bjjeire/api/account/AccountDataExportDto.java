package com.bjjeire.api.account;

import com.bjjeire.api.bjjeirecompetition.AgeCategory;
import com.bjjeire.api.bjjeirecompetition.Belt;
import com.bjjeire.api.bjjeirecompetition.Discipline;
import com.bjjeire.api.bjjeirecompetition.Gender;
import com.bjjeire.api.bjjeirecompetition.Medal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Everything BJJ Éire holds about the account holder (accounts User Story 6, #7028, research R7), downloaded as
 * {@code bjjeire-account-data.json}. Nothing about anyone else (#7029): no other competitor, no organiser name or note,
 * no payment provider id, and no internal account id. BJJ Éire never holds card details.
 *
 * @param exportedAt when the file was made
 * @param account the basic details
 * @param competitorDetails null until the holder gives them
 * @param competitionSignUps every sign-up still linked to the account, newest first
 * @param orders every linked order, newest first: placed signed in, or as a guest with the verified email
 */
public record AccountDataExportDto(
        Instant exportedAt,
        ExportedAccountDto account,
        CompetitorDetailsDto competitorDetails,
        List<ExportedSignUpDto> competitionSignUps,
        List<ExportedOrderDto> orders) {

    /**
     * The basic details.
     *
     * @param email the verified email the sign-in vouches for
     * @param firstName null before the first save
     * @param createdAt null before the first save
     * @param lastSignInAt the last signed-in request, to the day
     * @param inactivityWarnedAt set while an inactivity warning is pending
     */
    public record ExportedAccountDto(
            String email,
            String firstName,
            String lastName,
            Instant createdAt,
            Instant lastSignInAt,
            Instant inactivityWarnedAt) {}

    /**
     * One competition sign-up.
     *
     * @param competitionName null when the competition can no longer be found
     * @param division null when the division can no longer be found
     * @param status {@code AWAITING_PAYMENT}, {@code CONFIRMED}, {@code CANCELLED} or {@code EXPIRED}
     * @param displayName the name shown on the public division list
     * @param cancelledBy who cancelled: {@code COMPETITOR}, {@code ADMIN}, {@code COMPETITION} or {@code SYSTEM}
     * @param medal the medal this sign-up won, or null
     */
    public record ExportedSignUpDto(
            String id,
            String competitionId,
            String competitionName,
            LocalDate competitionDate,
            ExportedDivisionDto division,
            String status,
            String displayName,
            Academy academy,
            String affiliation,
            Instant createdAt,
            Instant acceptedPublicListingAt,
            Instant acceptedTermsAt,
            Instant cancelledAt,
            String cancelledBy,
            ExportedPaymentDto payment,
            ExportedRefundDto refund,
            Medal medal) {}

    /** The division entered. */
    public record ExportedDivisionDto(
            Discipline discipline, Gender gender, AgeCategory ageCategory, Belt belt, String weightClass) {}

    /**
     * What was charged.
     *
     * @param status {@code PENDING}, {@code PAID} or {@code FAILED}
     */
    public record ExportedPaymentDto(int amountCents, String currency, String status, Instant paidAt) {}

    /**
     * What was paid back.
     *
     * @param status {@code PENDING}, {@code REFUNDED} or {@code FAILED}
     */
    public record ExportedRefundDto(int amountCents, String status, Instant requestedAt, Instant completedAt) {}

    /**
     * One linked merch order.
     *
     * @param status {@code AWAITING_PAYMENT}, {@code CONFIRMED}, {@code DISPATCHED}, {@code EXPIRED} or
     *     {@code REFUNDED}
     * @param email the email the order was placed with
     */
    public record ExportedOrderDto(
            String id,
            String number,
            String status,
            Instant createdAt,
            List<ExportedOrderLineDto> lines,
            int itemsCents,
            int deliveryCents,
            int totalCents,
            String currency,
            String email,
            ExportedAddressDto address,
            Instant paidAt,
            Instant expiredAt,
            ExportedDispatchDto dispatch,
            ExportedRefundDto refund,
            Instant refundedAt) {}

    /**
     * One product and size, as bought.
     *
     * @param kind {@code RASHGUARD}, {@code SHORTS} or {@code T_SHIRT}
     */
    public record ExportedOrderLineDto(
            String productName, String kind, String size, int quantity, int unitPriceCents) {}

    /** Where the order went. */
    public record ExportedAddressDto(
            String name,
            String line1,
            String line2,
            String town,
            String county,
            String postcode,
            String country,
            String phone) {}

    /** When the order was sent, and its tracking reference if any. */
    public record ExportedDispatchDto(Instant dispatchedAt, String trackingReference) {}
}
