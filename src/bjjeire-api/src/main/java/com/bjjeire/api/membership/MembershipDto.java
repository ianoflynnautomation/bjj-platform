package com.bjjeire.api.membership;

import java.time.LocalDate;

/** A membership as the API returns it. */
public record MembershipDto(
        String id,
        String memberId,
        String planId,
        String soldAtLocationId,
        LocalDate startsOn,
        LocalDate endsOn,
        String state,
        Integer classesLeft,
        LocalDate nextBillingOn,
        String billingMode,
        Long version) {}
