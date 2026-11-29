package com.bjjeire.api.order;

/** What the return page may say about a payment (#7011, FR-014a). Wire values are UPPER_SNAKE. */
public enum CheckoutPaymentState {
    /** Stripe has not confirmed the payment yet. */
    AWAITING_PAYMENT,
    /** The payment was received and the order confirmed (or already sent). */
    CONFIRMED,
    /** The checkout closed unpaid, or the payment was returned. */
    NOT_PAID;

    static CheckoutPaymentState of(OrderStatus status) {
        return switch (status) {
            case AWAITING_PAYMENT -> AWAITING_PAYMENT;
            case CONFIRMED, DISPATCHED -> CONFIRMED;
            case EXPIRED, REFUNDED -> NOT_PAID;
        };
    }
}
