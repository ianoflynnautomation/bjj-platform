package com.bjjeire.api.membership;

import com.bjjeire.api.common.ValidObjectId;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** Moves a membership onto another plan without jumping state. */
public record ChangeMembershipCommand(
        @NotBlank @ValidObjectId String planId, @NotNull Long version) {}
