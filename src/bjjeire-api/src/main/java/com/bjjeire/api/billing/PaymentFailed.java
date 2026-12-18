package com.bjjeire.api.billing;

/** A charge failed. The id is the whole event (ADR-0017). */
public record PaymentFailed(String paymentId) {}
