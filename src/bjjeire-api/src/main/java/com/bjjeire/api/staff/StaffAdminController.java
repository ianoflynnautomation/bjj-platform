package com.bjjeire.api.staff;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.PagedResponse;
import com.bjjeire.api.common.PaginationRequest;
import com.bjjeire.api.common.ValidObjectId;
import com.bjjeire.api.staff.StaffCommands.InviteStaffCommand;
import com.bjjeire.api.staff.StaffCommands.UpdateStaffCommand;
import com.bjjeire.api.staff.StaffDtos.StaffLoginDto;
import com.bjjeire.api.web.ApiProblems;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.net.URI;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The owner's staff tools (spec 007 FR-001, FR-002, FR-005). Owner only; {@code SecurityConfig} enforces it. */
@Tag(name = "Staff administration")
@SecurityRequirement(name = "BearerAuth")
@Validated
@RestController
@Profile("!seeder")
@RequiredArgsConstructor
@RequestMapping(ApiRoutes.STAFF_ADMIN_LOGINS)
public class StaffAdminController {
    private static final String PROBLEM = "application/problem+json";

    private final StaffAdminService adminService;

    @GetMapping
    @Operation(summary = "List staff", description = "Invited and active logins, by name.")
    public ResponseEntity<PagedResponse<StaffLoginDto>> listStaffLogins(
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int pageSize) {
        return ResponseEntity.ok(
                adminService.list(new PaginationRequest(page, pageSize), ApiRoutes.STAFF_ADMIN_LOGINS));
    }

    @PostMapping
    @Operation(
            summary = "Invite a staff member",
            description = "Mails a link that works once within 7 days. An owner has no locations; every other role"
                    + " needs at least one open location. An email already invited or active is 409; a removed one"
                    + " is invited again.")
    @ApiResponse(responseCode = "201", description = "Invited")
    @ApiResponse(responseCode = "409", description = "Already staff", content = @Content(mediaType = PROBLEM))
    public ResponseEntity<StaffLoginDto> inviteStaff(@RequestBody @Valid InviteStaffCommand command) {
        StaffLoginDto invited = adminService.invite(command);
        return ResponseEntity.created(URI.create(ApiRoutes.STAFF_ADMIN_LOGINS + "/" + invited.id()))
                .body(invited);
    }

    @PutMapping("/{id}")
    @Operation(
            summary = "Change a staff member's name, role or locations",
            description = "Applies to their next request, within a minute. Send the version from the last read: a"
                    + " stale one is 409. Demoting the only active owner is 409 last-owner.")
    @ApiResponse(responseCode = "409", description = "Stale or last-owner", content = @Content(mediaType = PROBLEM))
    public ResponseEntity<StaffLoginDto> updateStaff(
            @PathVariable @ValidObjectId String id, @RequestBody @Valid UpdateStaffCommand command) {
        return adminService.update(id, command).map(ResponseEntity::ok).orElseThrow(ApiProblems::notFound);
    }

    @DeleteMapping("/{id}")
    @Operation(
            summary = "Remove a staff member",
            description = "Ends their sessions; they cannot sign in again. Removing the only active owner is 409"
                    + " last-owner.")
    @ApiResponse(responseCode = "204", description = "Removed")
    @ApiResponse(responseCode = "409", description = "last-owner", content = @Content(mediaType = PROBLEM))
    public ResponseEntity<Void> removeStaff(@PathVariable @ValidObjectId String id) {
        if (!adminService.remove(id)) {
            throw ApiProblems.notFound();
        }
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/invite")
    @Operation(
            summary = "Send a new invitation",
            description = "For a login that has not signed in yet. Earlier invitations stop working.")
    public ResponseEntity<StaffLoginDto> reinviteStaff(@PathVariable @ValidObjectId String id) {
        return adminService.reinvite(id).map(ResponseEntity::ok).orElseThrow(ApiProblems::notFound);
    }

    @DeleteMapping("/{id}/passkey/{passkeyId}")
    @Operation(summary = "Remove a staff member's passkey", description = "For a lost device.")
    public ResponseEntity<Void> removeStaffMemberPasskey(
            @PathVariable @ValidObjectId String id, @PathVariable @ValidObjectId String passkeyId) {
        if (!adminService.removePasskey(id, passkeyId)) {
            throw ApiProblems.notFound();
        }
        return ResponseEntity.noContent().build();
    }
}
