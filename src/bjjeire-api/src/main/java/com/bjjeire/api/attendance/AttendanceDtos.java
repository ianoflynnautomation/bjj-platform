package com.bjjeire.api.attendance;

import com.bjjeire.api.common.ValidObjectId;
import com.bjjeire.api.membership.AccessWindow;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Check-in commands and the shapes the kiosk and the attendance page read. */
public final class AttendanceDtos {
    private AttendanceDtos() {}

    /**
     * One check-in. {@code sessionId} is omitted for an entry that is not a class. {@code at} is the tablet's time when
     * it was offline.
     *
     * @param code a static code, or the rotating code as the member's phone shows it
     * @param sessionId the class occurrence, when this is a class
     * @param opId the caller's id for this attempt; repeating it changes nothing
     * @param at when the member was checked in
     */
    public record CheckInCommand(
            @NotBlank String code,
            @ValidObjectId String sessionId,
            @NotBlank String opId,
            Instant at) {}

    /**
     * What the check-in decided. {@code memberName} is set only when the member was let in.
     *
     * @param outcome {@code allowed}, {@code refused} or {@code overridden}
     * @param reason why a refusal or an override happened
     * @param memberId the member, omitted when the code is unknown
     * @param memberName the name shown on a successful check-in
     * @param attendanceId the attendance row, when one was recorded
     * @param accessEventId the access-log row, when facility access is on
     * @param opId the attempt id
     */
    public record CheckInResult(
            String outcome,
            String reason,
            String memberId,
            String memberName,
            String attendanceId,
            String accessEventId,
            String opId) {}

    /** A tablet catching up. Each item is one {@link CheckInCommand}. */
    public record SyncCheckInsCommand(@NotNull @Valid List<CheckInCommand> checkIns) {}

    /** One result per synced check-in, in the same order. */
    public record SyncCheckInsResult(List<CheckInResult> results) {}

    /**
     * Pairs a tablet at a location.
     *
     * @param locationId where the tablet checks people in
     * @param name what staff call this tablet
     */
    public record KioskPairCommand(
            @NotBlank @ValidObjectId String locationId,
            @NotBlank String name) {}

    /**
     * The device token is returned once. It is not stored.
     *
     * @param id the check-in point
     * @param deviceToken the bearer token for this tablet
     */
    public record KioskPairResult(String id, String locationId, String name, String deviceToken) {}

    /** Today's classes at the tablet's location. */
    public record KioskSession(String id, String name, Instant startsAt, Instant endsAt) {}

    /** What the tablet needs to decide offline. No names. */
    public record KioskMembership(
            String state,
            String planId,
            String kind,
            List<String> locationIds,
            boolean anyOpenHours,
            List<AccessWindow> accessWindows,
            Integer classesLeft,
            LocalDate nextBillingOn) {}

    /** A member's current static code and the memberships the tablet evaluates. */
    public record KioskCode(String memberId, String code, List<KioskMembership> memberships) {}

    /**
     * What a tablet caches for five minutes.
     *
     * @param pastDueRefuses the owner's policy
     * @param pastDueRefuseAfterDays days after the billing date before a past-due member is refused
     */
    public record KioskToday(
            String locationId,
            String timeZone,
            boolean pastDueRefuses,
            int pastDueRefuseAfterDays,
            List<KioskSession> sessions,
            List<KioskCode> codes) {}

    /**
     * Marks everyone named present at a class.
     *
     * @param opId the batch id; each member is recorded as this id plus their id
     */
    public record RollCallCommand(
            @NotBlank @ValidObjectId String sessionId,
            @NotEmpty List<@NotBlank @ValidObjectId String> memberIds,
            @NotBlank String opId,
            Instant at) {}

    /** Why staff are letting a refused member in. */
    public record AttendanceOverrideCommand(@NotBlank String reason) {}

    /**
     * The rotating code the member's phone shows. It changes when {@code expiresAt} passes.
     *
     * @param code the member id, a dot and the code for the current 30-second window. A tablet and the app take it as
     *     is
     * @param expiresAt when this code stops being the current one
     */
    public record CheckInCode(String code, Instant expiresAt) {}

    /**
     * A refusal staff can still override. It leaves out unknown codes, and members let in since.
     *
     * @param id the access event to override
     * @param className the class, when the attempt named one
     * @param startsAt when that class starts
     */
    public record RefusalDto(
            String id,
            String memberId,
            String memberName,
            String locationId,
            String sessionId,
            String className,
            Instant startsAt,
            Instant at,
            String reason) {}

    /**
     * One attendance row for the attendance page and a member's history.
     *
     * @param className the class, omitted for an entry that is not a class
     * @param startsAt when that class starts
     */
    public record AttendanceDto(
            String id,
            String memberId,
            String memberName,
            String sessionId,
            String className,
            Instant startsAt,
            String locationId,
            Instant at,
            LocalDate sessionDate,
            String method,
            String opId,
            String overrideBy,
            String overrideReason) {}
}
