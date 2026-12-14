package com.bjjeire.api.membership;

/** A plan's price at one location, in minor units. */
public record PlanPrice(String locationId, int amount, String currency) {}
