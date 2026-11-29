package com.bjjeire.api.order;

import java.time.Instant;
import java.util.List;

/**
 * An order as the account it is linked to sees it (#7009, ADR-0019). Never the account id, the client address or any
 * payment provider id.
 *
 * @param refundStatus set once a refund was asked for: {@code PENDING} shows as "refund pending"
 * @param canResumePayment true while the order awaits payment and its hold lasts: the same Stripe page can be opened
 *     again (#7008)
 */
public record AccountOrderDto(
        String id,
        String number,
        OrderStatus status,
        List<OrderLineDto> lines,
        int itemsCents,
        int deliveryCents,
        int totalCents,
        String currency,
        String email,
        DeliveryAddressDto address,
        Instant createdAt,
        Instant holdExpiresAt,
        Instant paidAt,
        OrderDispatchDto dispatch,
        OrderRefundStatus refundStatus,
        boolean canResumePayment) {}
