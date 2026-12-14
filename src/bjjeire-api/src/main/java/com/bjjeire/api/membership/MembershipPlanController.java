package com.bjjeire.api.membership;

import com.bjjeire.api.common.AiTool;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.PagedResponse;
import com.bjjeire.api.common.PaginationRequest;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Active plans anyone can read. */
@RestController
@RequestMapping(ApiRoutes.MEMBERSHIP_PLAN)
public class MembershipPlanController {
    private final MembershipPlanService plans;

    /** @param plans plans */
    public MembershipPlanController(MembershipPlanService plans) {
        this.plans = plans;
    }

    /**
     * @param locationId optional location
     * @param page 1-based
     * @param pageSize falls back to 20 outside 1–100
     * @return active plans
     */
    @GetMapping
    @AiTool(kind = "read", summary = "List active membership plans")
    public PagedResponse<MembershipPlanDto> list(
            @RequestParam(required = false) String locationId,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) int pageSize) {
        return plans.publicList(new PaginationRequest(page, pageSize), locationId);
    }
}
