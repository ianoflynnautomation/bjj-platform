package com.bjjeire.api.member;

import java.time.Instant;

/** The waiver a member signed. Stored, and not required to join while billing is off. */
public record MemberWaiver(String version, Instant signedAt, String signedBy) {}
