package com.bjjeire.api.order;

import java.time.Instant;
import java.util.List;

/**
 * One order in the account's list (#7008).
 *
 * @param itemCount the number of items, across every line
 * @param canResumePayment true while the order awaits payment and its hold lasts
 */
public record AccountOrderSummaryDto(
        String id,
        String number,
        Instant createdAt,
        OrderStatus status,
        List<OrderLineDto> lines,
        int itemCount,
        int totalCents,
        String currency,
        boolean canResumePayment) {}
