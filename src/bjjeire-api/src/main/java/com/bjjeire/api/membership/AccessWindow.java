package com.bjjeire.api.membership;

/** Hours a plan covers at one location. Check-in evaluates these in the location's time zone. */
public record AccessWindow(String locationId, int weekday, String from, String to) {}
