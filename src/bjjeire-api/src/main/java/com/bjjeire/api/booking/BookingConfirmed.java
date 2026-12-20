package com.bjjeire.api.booking;

/** A member took a place. The id is the whole event (ADR-0017). Trials are not members and do not publish this. */
public record BookingConfirmed(String bookingId) {}
