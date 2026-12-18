package com.bjjeire.api.billing;

/** An invoice was raised. The id is the whole event (ADR-0017). */
public record InvoiceRaised(String invoiceId) {}
