package com.bjjeire.api.membership;

/** A membership moved. The id is the whole event (ADR-0017). */
public record MembershipChanged(String membershipId) {}
