package com.bjjeire.api.attendance;

import com.bjjeire.api.attendance.AttendanceDtos.CheckInCommand;
import com.bjjeire.api.attendance.AttendanceDtos.CheckInResult;
import com.bjjeire.api.attendance.AttendanceDtos.KioskPairCommand;
import com.bjjeire.api.attendance.AttendanceDtos.KioskPairResult;
import com.bjjeire.api.attendance.AttendanceDtos.KioskToday;
import com.bjjeire.api.attendance.AttendanceDtos.SyncCheckInsCommand;
import com.bjjeire.api.attendance.AttendanceDtos.SyncCheckInsResult;
import com.bjjeire.api.common.AiTool;
import com.bjjeire.api.common.ApiRoutes;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The paired tablet, and the one route an owner uses to pair it. */
@RestController
@RequestMapping(ApiRoutes.ATTENDANCE + "/kiosk")
@Profile("!seeder")
public class KioskController {
    private final AttendanceService attendance;

    /** @param attendance check-in */
    public KioskController(AttendanceService attendance) {
        this.attendance = attendance;
    }

    /**
     * @param command the location and the name of the tablet
     * @return the device token, once
     */
    @PostMapping("/pair")
    @AiTool(kind = "write", confirm = true, summary = "Pair a check-in tablet and return its device token once")
    public ResponseEntity<KioskPairResult> pair(@Valid @RequestBody KioskPairCommand command) {
        KioskPairResult paired = attendance.pair(command);
        return ResponseEntity.created(URI.create(ApiRoutes.ATTENDANCE + "/admin/point/" + paired.id()))
                .body(paired);
    }

    /**
     * @param jwt the tablet's token; the location is the {@code loc} claim
     * @return today's classes and codes, with no member names
     */
    @GetMapping("/today")
    @AiTool(kind = "read", summary = "Today's classes and member codes for this check-in tablet")
    public KioskToday today(@AuthenticationPrincipal Jwt jwt) {
        return attendance.today(jwt.getClaimAsString("loc"));
    }

    /**
     * @param jwt the tablet
     * @param command the code and the attempt id
     * @return allowed or refused; repeating the attempt id changes nothing
     */
    @PostMapping("/check-in")
    @AiTool(kind = "write", confirm = true, summary = "Check a member in from a paired tablet")
    public CheckInResult checkIn(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CheckInCommand command) {
        return attendance.kioskCheckIn(jwt.getSubject(), jwt.getClaimAsString("loc"), command);
    }

    /**
     * @param jwt the tablet
     * @param command the check-ins the tablet stored while offline
     * @return one result per check-in
     */
    @PostMapping("/sync")
    @AiTool(kind = "write", confirm = true, summary = "Record check-ins a tablet stored while offline")
    public SyncCheckInsResult sync(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody SyncCheckInsCommand command) {
        return attendance.sync(jwt.getSubject(), jwt.getClaimAsString("loc"), command);
    }
}
