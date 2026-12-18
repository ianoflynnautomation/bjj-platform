package com.bjjeire.api.membership;

import com.bjjeire.api.common.ValidObjectId;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Joining online with Billing on (spec 010 #9211, #9212): a plan at one location, who pays, who trains, the waiver and
 * an optional discount code. A parent who does not train lists only the children.
 *
 * @param waiver required; refused with {@code WAIVER_REQUIRED} when absent
 * @param discountCode any case
 */
public record JoinCommand(
        @NotBlank @ValidObjectId String locationId,
        @NotBlank @ValidObjectId String planId,
        @NotNull @Valid JoinPayer payer,
        @NotEmpty @Size(max = 6) List<@Valid JoinMember> members,
        @Valid JoinWaiver waiver,
        @Size(max = 40) String discountCode) {

    /** Who pays. */
    public record JoinPayer(
            @NotBlank @Size(max = 120) String name,
            @NotBlank @Size(max = 254) String email) {}

    /**
     * One person who will train.
     *
     * @param email optional; without one a date of birth is needed
     * @param self the payer themselves: their email and their sign-in, when they joined signed in
     */
    public record JoinMember(@NotBlank @Size(max = 120) String name, String email, String dateOfBirth, boolean self) {}

    /** @param version the waiver text's version @param signedBy the name typed to sign it */
    public record JoinWaiver(
            @NotBlank @Size(max = 40) String version,
            @NotBlank @Size(max = 120) String signedBy) {}
}
