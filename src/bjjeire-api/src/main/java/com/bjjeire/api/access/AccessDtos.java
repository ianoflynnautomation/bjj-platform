package com.bjjeire.api.access;

import jakarta.validation.constraints.Min;
import java.time.Instant;

/** The access log and the owner's entry policy. */
public final class AccessDtos {
    private AccessDtos() {}

    /**
     * One line of the access log. Names are included: only an owner or a manager can read it.
     *
     * @param outcome {@code allowed}, {@code refused} or {@code overridden}
     * @param reason the refusal, kept on an override
     */
    public record AccessEventDto(
            String id,
            String memberId,
            String memberName,
            String checkInPointId,
            String checkInPointName,
            String locationId,
            String sessionId,
            Instant at,
            String outcome,
            String reason,
            String opId) {}

    /**
     * @param countEntriesAsAttendance whether a non-class entry is also an attendance
     * @param pastDueRefuses whether a past-due membership is refused once the grace has passed
     * @param pastDueRefuseAfterDays the grace, in days after the billing date
     * @param version the document version; 0 when the policy has never been saved
     */
    public record AccessSettingsDto(
            boolean countEntriesAsAttendance, boolean pastDueRefuses, int pastDueRefuseAfterDays, long version) {}

    /** Replaces the policy. {@code version} must be the one last read. */
    public record UpdateAccessSettingsCommand(
            boolean countEntriesAsAttendance,
            boolean pastDueRefuses,
            @Min(0) int pastDueRefuseAfterDays,
            Long version) {}
}
