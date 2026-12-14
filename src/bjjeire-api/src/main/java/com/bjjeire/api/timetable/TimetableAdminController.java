package com.bjjeire.api.timetable;

import com.bjjeire.api.common.AiTool;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.PagedResponse;
import com.bjjeire.api.common.PaginationRequest;
import com.bjjeire.api.common.ValidObjectId;
import com.bjjeire.api.common.VersionCommand;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Staff classes and sessions. */
@RestController
@RequestMapping(ApiRoutes.TIMETABLE + "/admin")
@SecurityRequirement(name = "BearerAuth")
public class TimetableAdminController {
    private final TimetableService timetable;

    /** @param timetable classes and sessions */
    public TimetableAdminController(TimetableService timetable) {
        this.timetable = timetable;
    }

    /** @param command the class @return the class */
    @PostMapping("/class")
    @AiTool(kind = "write", confirm = true, summary = "Add a weekly class")
    public ResponseEntity<TimetableClassDto> createClass(@Valid @RequestBody SaveClassCommand command) {
        TimetableClassDto created = timetable.createClass(command);
        return ResponseEntity.created(URI.create(ApiRoutes.TIMETABLE + "/admin/class/" + created.id()))
                .body(created);
    }

    /** @param page 1-based @param pageSize falls back to 20 outside 1–100 @return the page */
    @GetMapping("/class")
    @AiTool(kind = "read", summary = "List classes")
    public PagedResponse<TimetableClassDto> classes(
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) int pageSize) {
        return timetable.classes(new PaginationRequest(page, pageSize));
    }

    /** @param id the class @param command the replacement @return the class */
    @PutMapping("/class/{id}")
    @AiTool(kind = "write", confirm = true, summary = "Replace a weekly class")
    public TimetableClassDto updateClass(
            @PathVariable @ValidObjectId String id, @Valid @RequestBody SaveClassCommand command) {
        return timetable.updateClass(id, command);
    }

    /** @param locationId the location @param from the first day, or today @return sessions that week */
    @GetMapping("/session")
    @AiTool(kind = "read", summary = "List sessions for a week")
    public List<ClassSessionDto> sessions(
            @RequestParam @ValidObjectId String locationId, @RequestParam(required = false) LocalDate from) {
        return timetable.adminSessions(locationId, from);
    }

    /** @param id the session @param command the one-off change @return the session */
    @PutMapping("/session/{id}")
    @AiTool(kind = "write", confirm = true, summary = "Change one session without changing the class")
    public ClassSessionDto updateSession(
            @PathVariable @ValidObjectId String id, @Valid @RequestBody UpdateSessionCommand command) {
        return timetable.updateSession(id, command);
    }

    /** @param id the session @param command the version @return the cancelled session */
    @PostMapping("/session/{id}/cancel")
    @AiTool(kind = "write", confirm = true, summary = "Cancel one session")
    public ClassSessionDto cancel(@PathVariable @ValidObjectId String id, @Valid @RequestBody VersionCommand command) {
        return timetable.cancelSession(id, command.version());
    }
}
