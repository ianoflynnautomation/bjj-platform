package com.bjjeire.api.staff;

import com.bjjeire.api.common.StaffRole;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import tools.jackson.databind.JsonNode;

/** Write models of the staff feature (spec 007 slice 5). */
public final class StaffCommands {
    private StaffCommands() {}

    /** Ask for a sign-in link. Always 202. */
    public record SignInLinkCommand(
            @NotBlank @Email @Size(max = 254) String email) {}

    /** Redeem a mailed link. */
    public record RedeemLinkCommand(
            @NotBlank @Size(max = 100) String token) {}

    /** The browser's answer to a passkey sign-in. */
    public record PasskeySignInCommand(
            @NotBlank @Size(max = 24) String ceremonyId,

            @NotNull @Schema(type = "object", description = "PublicKeyCredential (JSON form)")
            JsonNode credential) {}

    /** The browser's answer to a passkey registration. */
    public record RegisterPasskeyCommand(
            @NotBlank @Size(max = 24) String ceremonyId,

            @NotNull @Schema(type = "object", description = "PublicKeyCredential (JSON form)")
            JsonNode credential,

            @Size(max = 60) String label) {}

    /**
     * Invite a person.
     *
     * @param locationIds empty for an owner; at least one open location for every other role
     */
    public record InviteStaffCommand(
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(max = 80) String displayName,
            @NotNull StaffRole role,
            @NotNull @Size(max = 100) List<@NotBlank @Size(max = 24) String> locationIds) {}

    /** Change a login's name, role or locations. Send the version from the last read. */
    public record UpdateStaffCommand(
            @NotBlank @Size(max = 80) String displayName,
            @NotNull StaffRole role,
            @NotNull @Size(max = 100) List<@NotBlank @Size(max = 24) String> locationIds,
            @NotNull Long version) {}

    /**
     * Grant an operator support access.
     *
     * @param hours how long, 1 to 8
     */
    public record CreateSupportGrantCommand(
            @NotBlank @Email @Size(max = 254) String operatorEmail,
            @NotBlank @Size(max = 200) String reason,
            @Min(1) @Max(8) int hours) {}

    /** Local development only (ADR-0014): sign in as this staff email, or the first active owner when null. */
    public record LocalStaffSignInCommand(
            @Email @Size(max = 254) String email) {}
}
