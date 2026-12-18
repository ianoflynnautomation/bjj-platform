package com.bjjeire.api.booking;

/** A booked place in a session was given back. The id is the whole event (ADR-0017). */
public record PlaceFreed(String sessionId) {}
