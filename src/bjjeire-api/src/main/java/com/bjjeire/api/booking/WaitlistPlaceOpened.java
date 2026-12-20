package com.bjjeire.api.booking;

/** The first person waiting moved into a freed place. The id is the whole event (ADR-0017). */
public record WaitlistPlaceOpened(String bookingId) {}
