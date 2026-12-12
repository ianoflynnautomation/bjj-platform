package com.bjjeire.api.staff;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.PagedResponse;
import com.bjjeire.api.common.PaginationRequest;
import com.bjjeire.api.common.ValidObjectId;
import com.bjjeire.api.staff.StaffCommands.CreateSupportGrantCommand;
import com.bjjeire.api.staff.StaffDtos.SupportActionDto;
import com.bjjeire.api.staff.StaffDtos.SupportGrantDto;
import com.bjjeire.api.web.ApiProblems;
import io.swagger.v3.oas.annotations.Operation;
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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Support access (spec 007 FR-006, #9106). An owner's own staff login only: an operator under support access cannot
 * grant or end it.
 */
@Tag(name = "Staff administration")
@SecurityRequirement(name = "BearerAuth")
@Validated
@RestController
@Profile("!seeder")
@RequiredArgsConstructor
@RequestMapping(ApiRoutes.STAFF_ADMIN_SUPPORT_GRANTS)
public class SupportGrantController {
    private final SupportGrantService grantService;

    @GetMapping
    @Operation(summary = "List support grants", description = "Newest first.")
    public ResponseEntity<PagedResponse<SupportGrantDto>> listSupportGrants(
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int pageSize) {
        return ResponseEntity.ok(
                grantService.list(new PaginationRequest(page, pageSize), ApiRoutes.STAFF_ADMIN_SUPPORT_GRANTS));
    }

    @PostMapping
    @Operation(
            summary = "Grant an operator support access",
            description =
                    "For 1 to 8 hours. Mails the operator a link that works once. Everything they do is recorded.")
    public ResponseEntity<SupportGrantDto> createSupportGrant(@RequestBody @Valid CreateSupportGrantCommand command) {
        SupportGrantDto grant = grantService.create(command);
        return ResponseEntity.created(URI.create(ApiRoutes.STAFF_ADMIN_SUPPORT_GRANTS + "/" + grant.id()))
                .body(grant);
    }

    @PostMapping("/{id}/end")
    @Operation(summary = "End support access now", description = "409 when it has already ended.")
    public ResponseEntity<SupportGrantDto> endSupportGrant(@PathVariable @ValidObjectId String id) {
        return grantService.end(id).map(ResponseEntity::ok).orElseThrow(ApiProblems::notFound);
    }

    @GetMapping("/{id}/action")
    @Operation(summary = "What was done under a support grant", description = "Every request and write, oldest first.")
    public ResponseEntity<PagedResponse<SupportActionDto>> listSupportGrantActions(
            @PathVariable @ValidObjectId String id,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "50") @Min(1) @Max(100) int pageSize) {
        return grantService
                .actions(
                        id,
                        new PaginationRequest(page, pageSize),
                        ApiRoutes.STAFF_ADMIN_SUPPORT_GRANTS + "/" + id + "/action")
                .map(ResponseEntity::ok)
                .orElseThrow(ApiProblems::notFound);
    }
}
