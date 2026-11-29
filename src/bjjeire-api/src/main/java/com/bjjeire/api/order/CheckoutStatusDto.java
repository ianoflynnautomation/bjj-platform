package com.bjjeire.api.order;

/**
 * What the page Stripe returns a shopper to shows: the order number and whether payment is confirmed, and nothing
 * personal (#7011, FR-014a). Anyone holding the Stripe Checkout session id may ask, for 24 hours.
 */
public record CheckoutStatusDto(String orderNumber, CheckoutPaymentState paymentState) {}
