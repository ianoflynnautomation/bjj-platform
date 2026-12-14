package com.bjjeire.api.membership;

/** Hours a plan covers at one location. Stored for check-in; not evaluated in this slice. */
public record AccessWindow(String locationId, int weekday, String from, String to) {}
