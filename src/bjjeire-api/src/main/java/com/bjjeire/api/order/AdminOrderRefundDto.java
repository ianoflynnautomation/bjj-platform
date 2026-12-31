package com.bjjeire.api.order;

import java.time.Instant;

/**
 * An order's refund for the organiser: how far it got at Stripe, and why it failed if it did (#6020, #6021). The amount
 * and the reason are null for front desk.
 */
public record AdminOrderRefundDto(
        OrderRefundStatus status,
        Integer amountCents,
        int attempts,
        Instant requestedAt,
        Instant completedAt,
        String failureReason) {}
