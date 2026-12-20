package com.bjjeire.api.attendance;

import com.bjjeire.api.attendance.AttendanceDtos.CheckInCode;
import com.bjjeire.api.attendance.AttendanceDtos.CheckInCommand;
import com.bjjeire.api.attendance.AttendanceDtos.CheckInResult;
import com.bjjeire.api.common.AiTool;
import com.bjjeire.api.common.ApiRoutes;
import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The signed-in athlete checking in with a rotating code. */
@RestController
@RequestMapping(ApiRoutes.ME_CHECK_IN)
@Profile("!seeder")
public class MeCheckInController {
    private final AttendanceService attendance;

    /** @param attendance check-in */
    public MeCheckInController(AttendanceService attendance) {
        this.attendance = attendance;
    }

    /**
     * @param jwt the athlete; the subject is their athlete id
     * @param command the rotating code and the attempt id
     * @return allowed or refused
     */
    @PostMapping
    @AiTool(kind = "write", confirm = true, summary = "Check the signed-in member in with their rotating code")
    public CheckInResult checkIn(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CheckInCommand command) {
        return attendance.appCheckIn(jwt.getSubject(), command);
    }

    /**
     * @param jwt the athlete
     * @return the code their phone shows now, and when it changes
     */
    @GetMapping
    @AiTool(kind = "read", summary = "Read the signed-in member's current check-in code")
    public CheckInCode code(@AuthenticationPrincipal Jwt jwt) {
        return attendance.rotatingCode(jwt.getSubject());
    }
}
