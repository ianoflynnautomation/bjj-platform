package com.bjjeire.api.membership;

import java.util.List;

/** A plan as the API returns it. */
public record MembershipPlanDto(
        String id,
        String name,
        String kind,
        List<String> locationIds,
        List<PlanPrice> prices,
        String period,
        Integer termPeriods,
        Integer classCount,
        Integer signUpFee,
        int trialDays,
        List<AccessWindow> accessWindows,
        boolean anyOpenHours,
        PlanCancellation cancellation,
        PlanFreeze freeze,
        boolean active,
        Long version) {}
