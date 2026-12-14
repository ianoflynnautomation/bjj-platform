package com.bjjeire.api.timetable;

/** A session was cancelled. Booking reacts in a later slice. The id is the whole event. */
public record ClassSessionCancelled(String sessionId) {}
