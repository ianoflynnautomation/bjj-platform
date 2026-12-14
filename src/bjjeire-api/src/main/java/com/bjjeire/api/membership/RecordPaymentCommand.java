package com.bjjeire.api.membership;

import com.bjjeire.api.common.ValidObjectId;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** A cash, bank transfer or other hand payment. */
public record RecordPaymentCommand(
        @NotBlank @ValidObjectId String membershipId,
        @NotNull @Positive Integer amount,
        @NotBlank String paidOn,
        @NotBlank String method) {}
