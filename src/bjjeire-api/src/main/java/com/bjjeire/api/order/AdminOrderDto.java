package com.bjjeire.api.order;

import java.time.Instant;
import java.util.List;

/**
 * An order as the organiser sees it to fulfil it (#6018, FR-018): what was bought, what was paid, the shopper's contact
 * and delivery details, and where the payment, refund and dispatch stand. Never the account id or the client address.
 * For front desk the email, phone, every amount, the Stripe account and the platform fee are null (spec 007 FR-001b,
 * #9107).
 *
 * @param paymentUnconfirmed Stripe reports the payment but no webhook confirmed it; resolve it by hand
 * @param refund set once a refund was asked for; {@code FAILED} means Stripe could not complete it (#6021)
 * @param releasedAt when the account the order belonged to was deleted; null while it belongs to an account or never
 *     did. A released order is fulfilled as any other, and its mails carry no account link (#7023, #7025)
 * @param stripeAccount the connected Stripe account the order was paid into; null for the platform's own account,
 *     before the organisation connected one (spec 007 slice 6)
 * @param applicationFeeCents the platform fee taken on the payment; 0 while the rate is 0%
 * @param channel {@code ONLINE}, or {@code POS} for a merch sale at the front desk (spec 010 slice S9): handed over at
 *     once, with no email or address, and refunded through the gym's billing, not the shop
 */
public record AdminOrderDto(
        String id,
        String number,
        OrderStatus status,
        Instant createdAt,
        Instant paidAt,
        List<OrderLineDto> lines,
        Integer itemsCents,
        Integer deliveryCents,
        Integer totalCents,
        String currency,
        String email,
        DeliveryAddressDto address,
        OrderPaymentStatus paymentStatus,
        boolean paymentUnconfirmed,
        AdminOrderRefundDto refund,
        OrderDispatchDto dispatch,
        Instant releasedAt,
        String stripeAccount,
        Integer applicationFeeCents,
        OrderChannel channel) {}
