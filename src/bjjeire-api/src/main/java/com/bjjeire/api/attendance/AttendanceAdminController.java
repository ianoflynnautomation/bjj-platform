package com.bjjeire.api.attendance;

import com.bjjeire.api.attendance.AttendanceDtos.AttendanceDto;
import com.bjjeire.api.attendance.AttendanceDtos.AttendanceOverrideCommand;
import com.bjjeire.api.attendance.AttendanceDtos.CheckInResult;
import com.bjjeire.api.attendance.AttendanceDtos.RefusalDto;
import com.bjjeire.api.attendance.AttendanceDtos.RollCallCommand;
import com.bjjeire.api.common.AiTool;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.PagedResponse;
import com.bjjeire.api.common.PaginationRequest;
import com.bjjeire.api.common.ValidObjectId;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The roll, an override, and the attendance list. */
@RestController
@RequestMapping(ApiRoutes.ATTENDANCE + "/admin")
@Profile("!seeder")
public class AttendanceAdminController {
    private final AttendanceService attendance;

    /** @param attendance check-in */
    public AttendanceAdminController(AttendanceService attendance) {
        this.attendance = attendance;
    }

    /**
     * @param locationId optional location
     * @param memberId optional member, for their history
     * @param page 1-based
     * @param pageSize falls back to 20 outside 1–100
     * @return attendance, newest first
     */
    @GetMapping
    @AiTool(kind = "read", summary = "List attendance, newest first")
    public PagedResponse<AttendanceDto> list(
            @RequestParam(required = false) String locationId,
            @RequestParam(required = false) @ValidObjectId String memberId,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) int pageSize) {
        return attendance.list(new PaginationRequest(page, pageSize), locationId, memberId);
    }

    /** @return refusals of the last 24 hours that can be overridden, newest first */
    @GetMapping("/refusal")
    @AiTool(kind = "read", summary = "List refused check-ins staff can still override")
    public List<RefusalDto> refusals() {
        return attendance.refusals();
    }

    /**
     * @param command the class and the members present
     * @return one result per member; repeating the batch changes nothing
     */
    @PostMapping("/roll-call")
    @AiTool(kind = "write", confirm = true, summary = "Mark members present at a class")
    public List<CheckInResult> rollCall(@Valid @RequestBody RollCallCommand command) {
        return attendance.rollCall(command);
    }

    /**
     * @param id the refusal to override
     * @param command why staff are letting the member in
     * @return the override; the refusal stays in the access log
     */
    @PostMapping("/{id}/override")
    @AiTool(kind = "write", confirm = true, summary = "Let a refused member in and record the reason")
    public CheckInResult override(
            @PathVariable @ValidObjectId String id, @Valid @RequestBody AttendanceOverrideCommand command) {
        return attendance.override(id, command);
    }

    /** @param id the check-in point whose tablet should stop working */
    @PostMapping("/point/{id}/revoke")
    @AiTool(kind = "write", confirm = true, summary = "Revoke a paired check-in tablet")
    public ResponseEntity<Void> revoke(@PathVariable @ValidObjectId String id) {
        attendance.revoke(id);
        return ResponseEntity.noContent().build();
    }
}
