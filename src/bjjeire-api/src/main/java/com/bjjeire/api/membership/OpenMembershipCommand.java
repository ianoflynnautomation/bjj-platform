package com.bjjeire.api.membership;

import com.bjjeire.api.common.ValidObjectId;
import jakarta.validation.constraints.NotBlank;

/** Opens a membership at the join location. {@code startsOn} is an ISO date, or today when absent. */
public record OpenMembershipCommand(
        @NotBlank @ValidObjectId String memberId,
        @NotBlank @ValidObjectId String planId,
        @NotBlank @ValidObjectId String soldAtLocationId,
        String startsOn) {}
