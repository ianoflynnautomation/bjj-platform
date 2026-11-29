package com.bjjeire.api.order;

import java.time.Instant;

/**
 * Where to send the shopper to pay. Carries no key: an order is read only through the account it is linked to
 * (ADR-0019).
 *
 * @param orderNumber shown on the return page and in the basket's "Return to payment"
 * @param checkoutUrl the hosted Stripe Checkout page
 * @param holdExpiresAt the stock is released at this instant unless paid
 * @param totalCents items plus delivery, in euro cents
 */
public record OrderCheckoutDto(
        String orderId, String orderNumber, String checkoutUrl, Instant holdExpiresAt, int totalCents) {}
