package com.bjjeire.api.booking;

import com.bjjeire.api.common.ValidObjectId;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

/** Booking's wire shape (spec 010 slice S7). Amounts are minor units of {@code currency}. */
public final class BookingDtos {
    private BookingDtos() {}

    /**
     * One booking: a place in a session or a private lesson, for a member or a trial visitor.
     *
     * @param memberName the member's name, or the trial visitor's
     * @param trial whether this is a visitor's trial
     * @param state {@code booked}, {@code waitlisted}, {@code cancelled}, {@code lateCancelled}, {@code attended} or
     *     {@code noShow}
     * @param waitlistPosition 1 for the first person waiting; only while waitlisted
     * @param rule the cancellation rule shown when it was booked
     * @param fee a late-cancel or no-show fee, when one applied
     * @param payment private lessons only: {@code toPay}, {@code invoiced} or {@code free}
     */
    public record BookingDto(
            String id,
            String sessionId,
            String privateSlotId,
            String locationId,
            String memberId,
            String memberName,
            boolean trial,
            String className,
            Instant startsAt,
            Instant endsAt,
            String state,
            Integer waitlistPosition,
            String rule,
            Integer fee,
            String currency,
            String payment,
            Long version) {}

    /**
     * Book a place in a session, for the caller or for someone they pay for or look after.
     *
     * @param memberId who the place is for; the caller's own member when absent
     * @param waitlist join the waitlist when the session is full
     */
    public record BookCommand(
            @NotBlank @ValidObjectId String sessionId,
            @ValidObjectId String memberId,
            Boolean waitlist) {}

    /** @param memberId who the lesson is for; the caller's own member when absent */
    public record BookPrivateCommand(@ValidObjectId String memberId) {}

    /**
     * One location's booking rules.
     *
     * @param lateRule {@code none}, {@code useCredit} or {@code fee}
     * @param description the sentence members are shown when booking
     */
    public record BookingRulesDto(
            String locationId,
            int cancelWindowHours,
            String lateRule,
            int lateFee,
            String currency,
            int waitlistCutOffHours,
            int trialLimit,
            String description,
            Long version) {}

    /** Replaces one location's booking rules. A stale version is 409. */
    public record SaveBookingRulesCommand(
            @Min(0) @Max(168) int cancelWindowHours,
            @NotBlank String lateRule,
            @Min(0) int lateFee,
            @Min(0) @Max(168) int waitlistCutOffHours,
            @Min(1) @Max(20) int trialLimit,
            @NotNull Long version) {}

    /** @param state {@code open} or {@code booked} */
    public record PrivateSlotDto(
            String id,
            String coachId,
            String coachName,
            String locationId,
            Instant startsAt,
            int durationMinutes,
            int price,
            String currency,
            String state,
            Long version) {}

    /** A private-lesson time. A coach may offer only their own. */
    public record SavePrivateSlotCommand(
            @NotBlank @ValidObjectId String locationId,
            @NotBlank @ValidObjectId String coachId,
            @NotNull Instant startsAt,
            @Min(15) @Max(480) int durationMinutes,
            @Min(0) int price) {}

    /** @param placesLeft null when the class has no capacity */
    public record TrialSessionDto(
            String sessionId,
            String classId,
            String className,
            String locationId,
            Instant startsAt,
            Instant endsAt,
            Integer placesLeft) {}

    /** A visitor's trial: a name and an email. */
    public record TrialCommand(
            @NotBlank @ValidObjectId String sessionId,
            @NotBlank @Size(max = 200) String name,
            @NotBlank @Email @Size(max = 254) String email) {}

    public record TrialResultDto(String bookingId, String sessionId, String className, Instant startsAt) {}
}
