package com.bjjeire.api.membership;

/** Whether a membership on this plan can be frozen, and for how long. */
public record PlanFreeze(boolean allowed, int maxWeeks) {}
