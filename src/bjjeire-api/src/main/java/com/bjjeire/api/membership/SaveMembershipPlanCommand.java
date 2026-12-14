package com.bjjeire.api.membership;

import com.bjjeire.api.common.ValidObjectId;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

/** What staff send to add or replace a plan. */
public record SaveMembershipPlanCommand(
        @NotBlank String name,
        @NotBlank String kind,
        @NotEmpty List<@ValidObjectId String> locationIds,
        @NotEmpty List<PlanPrice> prices,
        String period,
        Integer termPeriods,
        Integer classCount,
        Integer signUpFee,
        @NotNull Integer trialDays,
        List<AccessWindow> accessWindows,
        boolean anyOpenHours,
        PlanCancellation cancellation,
        PlanFreeze freeze,
        @NotNull Boolean active,
        Long version) {}
