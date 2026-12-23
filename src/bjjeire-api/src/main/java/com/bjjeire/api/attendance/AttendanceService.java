package com.bjjeire.api.attendance;

import com.bjjeire.api.attendance.AttendanceDtos.AttendanceDto;
import com.bjjeire.api.attendance.AttendanceDtos.AttendanceOverrideCommand;
import com.bjjeire.api.attendance.AttendanceDtos.CheckInCode;
import com.bjjeire.api.attendance.AttendanceDtos.CheckInCommand;
import com.bjjeire.api.attendance.AttendanceDtos.CheckInResult;
import com.bjjeire.api.attendance.AttendanceDtos.KioskPairCommand;
import com.bjjeire.api.attendance.AttendanceDtos.KioskPairResult;
import com.bjjeire.api.attendance.AttendanceDtos.KioskToday;
import com.bjjeire.api.attendance.AttendanceDtos.RefusalDto;
import com.bjjeire.api.attendance.AttendanceDtos.RollCallCommand;
import com.bjjeire.api.attendance.AttendanceDtos.SyncCheckInsCommand;
import com.bjjeire.api.attendance.AttendanceDtos.SyncCheckInsResult;
import com.bjjeire.api.common.PagedResponse;
import com.bjjeire.api.common.PaginationRequest;
import java.util.List;

/** Check-in, the paired tablet, and the roll. */
public interface AttendanceService {
    /** Pairs a tablet. The token in the result is shown once. */
    KioskPairResult pair(KioskPairCommand command);

    /** Stops a tablet's token from checking anyone in. */
    void revoke(String pointId);

    /** Today's classes and the codes the tablet may accept. No member names. */
    KioskToday today(String locationId);

    /** One check-in from a paired tablet. Repeating {@code opId} changes nothing. */
    CheckInResult kioskCheckIn(String pointId, String locationId, CheckInCommand command);

    /** The tablet's queued check-ins, each idempotent by its own {@code opId}. */
    SyncCheckInsResult sync(String pointId, String locationId, SyncCheckInsCommand command);

    /** The signed-in athlete's own check-in. The code is the rotating one. */
    CheckInResult appCheckIn(String athleteId, CheckInCommand command);

    /** The rotating code the signed-in member's phone shows for this window. */
    CheckInCode rotatingCode(String athleteId);

    /** Marks the named members present at a class. */
    List<CheckInResult> rollCall(RollCallCommand command);

    /** Lets a refused member in. The refusal stays in the access log. */
    CheckInResult override(String accessEventId, AttendanceOverrideCommand command);

    /** Refusals of the last 24 hours the caller can still override, newest first. */
    List<RefusalDto> refusals();

    /** Attendance at the locations the caller works at, newest first. {@code memberId} narrows it to one member. */
    PagedResponse<AttendanceDto> list(PaginationRequest page, String locationId, String memberId);
}
