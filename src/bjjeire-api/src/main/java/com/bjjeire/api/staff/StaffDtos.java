package com.bjjeire.api.staff;

import com.bjjeire.api.common.StaffRole;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;
import tools.jackson.databind.JsonNode;

/** Read models of the staff feature (spec 007 slice 5). */
public final class StaffDtos {
    private StaffDtos() {}

    /**
     * A signed-in staff member or operator. The refresh token is in the cookie, never here.
     *
     * @param accessToken the bearer value, valid 15 minutes
     * @param expiresAt when it stops working; refresh before then
     * @param staff who is signed in
     */
    public record StaffSessionDto(String accessToken, Instant expiresAt, StaffMeDto staff) {}

    /**
     * Who is signed in.
     *
     * @param id the login id; for support access the grant id
     * @param email the login's email; for support access the operator's
     * @param locationIds the locations they work at; empty for an owner and for support access (every location)
     * @param support true for an operator under a support grant
     * @param supportEndsAt when the grant ends, for support access
     * @param passkeys the login's passkeys; empty for support access
     */
    public record StaffMeDto(
            String id,
            String email,
            String displayName,
            StaffRole role,
            List<String> locationIds,
            boolean support,
            Instant supportEndsAt,
            List<StaffPasskeyDto> passkeys) {}

    /** A registered passkey. */
    public record StaffPasskeyDto(String id, String label, Instant createdAt, Instant lastUsedAt) {}

    /**
     * The options for one passkey ceremony.
     *
     * @param ceremonyId send it back with the browser's answer, within 5 minutes
     * @param publicKey WebAuthn options in their JSON form, for {@code navigator.credentials}
     */
    public record PasskeyOptionsDto(
            String ceremonyId,

            @Schema(type = "object", description = "WebAuthn options (JSON form)")
            JsonNode publicKey) {}

    /** A staff login as the owner manages it. */
    public record StaffLoginDto(
            String id,
            String email,
            String displayName,
            StaffRole role,
            List<String> locationIds,
            StaffLoginState state,
            List<StaffPasskeyDto> passkeys,
            Instant createdAt,
            Long version) {}

    /**
     * A support grant.
     *
     * @param live whether the operator can act under it now
     */
    public record SupportGrantDto(
            String id,
            String operatorEmail,
            String reason,
            String grantedBy,
            Instant startsAt,
            Instant endsAt,
            Instant endedAt,
            boolean live) {}

    /**
     * One recorded action under a support grant.
     *
     * @param action {@code SupportRequest} for each request, or the audited write
     * @param entityType for a request, the method and path
     */
    public record SupportActionDto(Instant at, String action, String entityType, String entityId) {}
}
