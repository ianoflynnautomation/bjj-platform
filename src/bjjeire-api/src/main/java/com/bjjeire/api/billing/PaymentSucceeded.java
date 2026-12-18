package com.bjjeire.api.billing;

/** A payment was confirmed by its processor's event. The id is the whole event (ADR-0017). */
public record PaymentSucceeded(String paymentId) {}
