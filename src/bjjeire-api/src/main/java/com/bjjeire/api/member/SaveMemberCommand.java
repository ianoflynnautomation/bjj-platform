package com.bjjeire.api.member;

import com.bjjeire.api.common.ValidObjectId;
import jakarta.validation.constraints.NotBlank;
import java.util.List;

/** What staff send to add or replace a member. {@code planId} opens a membership on create. */
public record SaveMemberCommand(
        @NotBlank String name,
        String email,
        String phone,
        String dateOfBirth,
        @NotBlank @ValidObjectId String homeLocationId,
        @ValidObjectId String payerId,
        List<@ValidObjectId String> guardianIds,
        MemberWaiver waiver,
        String athleteId,
        @ValidObjectId String planId,
        Long version) {}
