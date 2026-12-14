package com.bjjeire.api.member;

import java.util.List;

/** A member as the API returns it. Contact fields are omitted when the caller may not see them. */
public record MemberDto(
        String id,
        String name,
        String email,
        String phone,
        String dateOfBirth,
        String homeLocationId,
        String payerId,
        List<String> guardianIds,
        MemberWaiver waiver,
        String athleteId,
        String state,
        Long version) {}
