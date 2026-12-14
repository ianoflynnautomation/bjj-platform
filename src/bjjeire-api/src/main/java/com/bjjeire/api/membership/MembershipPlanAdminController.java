package com.bjjeire.api.membership;

import com.bjjeire.api.common.AiTool;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.PagedResponse;
import com.bjjeire.api.common.PaginationRequest;
import com.bjjeire.api.common.ValidObjectId;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Staff plans. */
@RestController
@RequestMapping(ApiRoutes.MEMBERSHIP_PLAN + "/admin")
@SecurityRequirement(name = "BearerAuth")
public class MembershipPlanAdminController {
    private final MembershipPlanService plans;

    /** @param plans plans */
    public MembershipPlanAdminController(MembershipPlanService plans) {
        this.plans = plans;
    }

    /** @param command the plan @return the stored plan */
    @PostMapping
    @AiTool(kind = "write", confirm = true, summary = "Add a membership plan")
    public ResponseEntity<MembershipPlanDto> create(@Valid @RequestBody SaveMembershipPlanCommand command) {
        MembershipPlanDto created = plans.create(command);
        return ResponseEntity.created(URI.create(ApiRoutes.MEMBERSHIP_PLAN + "/admin/" + created.id()))
                .body(created);
    }

    /** @param page 1-based @param pageSize falls back to 20 outside 1–100 @return the page */
    @GetMapping
    @AiTool(kind = "read", summary = "List membership plans")
    public PagedResponse<MembershipPlanDto> list(
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) int pageSize) {
        return plans.adminList(new PaginationRequest(page, pageSize));
    }

    /** @param id the plan @return the plan */
    @GetMapping("/{id}")
    @AiTool(kind = "read", summary = "Read one membership plan")
    public MembershipPlanDto get(@PathVariable @ValidObjectId String id) {
        return plans.get(id);
    }

    /** @param id the plan @param command the replacement @return the plan */
    @PutMapping("/{id}")
    @AiTool(kind = "write", confirm = true, summary = "Replace a membership plan")
    public MembershipPlanDto update(
            @PathVariable @ValidObjectId String id, @Valid @RequestBody SaveMembershipPlanCommand command) {
        return plans.update(id, command);
    }
}
