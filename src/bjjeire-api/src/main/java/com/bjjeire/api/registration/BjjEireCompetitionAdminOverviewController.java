package com.bjjeire.api.registration;

import com.bjjeire.api.bjjeirecompetition.BjjEireCompetitionService;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.PagedResponse;
import com.bjjeire.api.common.PaginationRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The admin overview's competition counts and the sign-up list across competitions (#8003). In the {@code registration}
 * package because it counts and lists sign-ups. Every route needs the organiser's token; {@code SecurityConfig}
 * enforces it.
 */
@Tag(name = "BJJ Éire competition administration")
@SecurityRequirement(name = "BearerAuth")
@RestController
@RequiredArgsConstructor
@RequestMapping(BjjEireCompetitionAdminOverviewController.ADMIN)
public class BjjEireCompetitionAdminOverviewController {
    static final String ADMIN = ApiRoutes.BJJEIRE_COMPETITION + "/admin";

    private final BjjEireCompetitionService bjjEireCompetitionService;
    private final RegistrationAdminService adminService;

    @GetMapping("/summary")
    @Operation(
            summary = "Count what BJJ Éire competitions have waiting for the organiser",
            description = "openForSignUp is the total of GET /admin?openForSignUp=true; awaitingPayment is the total"
                    + " of GET /admin/registration?status=AWAITING_PAYMENT. Zero when nothing waits.")
    public ResponseEntity<BjjEireCompetitionAdminSummaryDto> getBjjEireCompetitionSummary() {
        return ResponseEntity.ok(new BjjEireCompetitionAdminSummaryDto(
                bjjEireCompetitionService.countOpenForSignUp(), adminService.countAwaitingPayment()));
    }

    @GetMapping("/registration")
    @Operation(
            summary = "List sign-ups across every competition",
            description = "Oldest first, every status unless status is given. Each row names its competitionId and has"
                    + " the competitor's private details, as the per-competition list does.")
    public ResponseEntity<PagedResponse<AdminRegistrationDto>> listAllBjjEireCompetitionRegistrations(
            @RequestParam(required = false) RegistrationStatus status,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int pageSize) {
        return ResponseEntity.ok(
                adminService.listAll(status, new PaginationRequest(page, pageSize), ADMIN + "/registration"));
    }
}
