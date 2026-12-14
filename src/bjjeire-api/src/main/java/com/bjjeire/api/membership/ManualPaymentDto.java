package com.bjjeire.api.membership;

import java.time.Instant;

/** A hand payment. There is no client secret. */
public record ManualPaymentDto(
        String id,
        String membershipId,
        String memberId,
        String locationId,
        String processor,
        String method,
        int amount,
        String currency,
        String status,
        Instant at,
        Long version) {}
