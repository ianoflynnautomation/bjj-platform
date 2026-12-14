package com.bjjeire.api.membership;

/** How much notice a cancel takes. Zero finishes in one step. */
public record PlanCancellation(int noticeDays) {}
