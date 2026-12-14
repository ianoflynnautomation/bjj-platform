package com.bjjeire.api.membership;

import com.bjjeire.api.common.AiTool;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.GymLocations;
import com.bjjeire.api.common.PagedResponse;
import com.bjjeire.api.common.PaginationRequest;
import com.bjjeire.api.common.ValidObjectId;
import com.bjjeire.api.common.VersionCommand;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Staff memberships: open, freeze, thaw, change and cancel. */
@RestController
@RequestMapping(ApiRoutes.MEMBERSHIP + "/admin")
@SecurityRequirement(name = "BearerAuth")
public class MembershipAdminController {
    private final MembershipService memberships;
    private final GymLocations gymLocations;

    /** @param memberships memberships @param gymLocations where Gym is on */
    public MembershipAdminController(MembershipService memberships, GymLocations gymLocations) {
        this.memberships = memberships;
        this.gymLocations = gymLocations;
    }

    /** @param command the member, plan and join location @return the membership */
    @PostMapping
    @AiTool(kind = "write", confirm = true, summary = "Open a membership")
    public ResponseEntity<MembershipDto> open(@Valid @RequestBody OpenMembershipCommand command) {
        MembershipDto created = memberships.open(command);
        return ResponseEntity.created(URI.create(ApiRoutes.MEMBERSHIP + "/admin/" + created.id()))
                .body(created);
    }

    /** @param memberId optional member @param page 1-based @param pageSize falls back to 20 @return the page */
    @GetMapping
    @AiTool(kind = "read", summary = "List memberships")
    public PagedResponse<MembershipDto> list(
            @RequestParam(required = false) String memberId,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) int pageSize) {
        return memberships.list(new PaginationRequest(page, pageSize), memberId, gymLocations.openToStaff());
    }

    /** @param id the membership @param command the version @return the frozen membership */
    @PostMapping("/{id}/freeze")
    @AiTool(kind = "write", confirm = true, summary = "Freeze a membership")
    public MembershipDto freeze(@PathVariable @ValidObjectId String id, @Valid @RequestBody VersionCommand command) {
        return memberships.freeze(id, command.version());
    }

    /** @param id the membership @param command the version @return the active membership */
    @PostMapping("/{id}/thaw")
    @AiTool(kind = "write", confirm = true, summary = "Thaw a membership")
    public MembershipDto thaw(@PathVariable @ValidObjectId String id, @Valid @RequestBody VersionCommand command) {
        return memberships.thaw(id, command.version());
    }

    /** @param id the membership @param command the new plan @return the membership */
    @PostMapping("/{id}/change")
    @AiTool(kind = "write", confirm = true, summary = "Move a membership onto another plan")
    public MembershipDto change(
            @PathVariable @ValidObjectId String id, @Valid @RequestBody ChangeMembershipCommand command) {
        return memberships.change(id, command);
    }

    /** @param id the membership @param command the version @return the membership after cancel */
    @PostMapping("/{id}/cancel")
    @AiTool(kind = "write", confirm = true, summary = "Cancel a membership")
    public MembershipDto cancel(@PathVariable @ValidObjectId String id, @Valid @RequestBody VersionCommand command) {
        return memberships.cancel(id, command.version());
    }
}
