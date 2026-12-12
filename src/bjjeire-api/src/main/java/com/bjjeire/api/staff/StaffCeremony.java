package com.bjjeire.api.staff;

import java.time.Duration;
import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * A WebAuthn challenge between its two requests (specs/database-contracts/staff-ceremony.md). The options are rebuilt
 * from the challenge: Spring Security's WebAuthn Jackson module writes options but does not read them back.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(StaffCeremony.ENTITY_NAME)
public class StaffCeremony {
    public static final String ENTITY_NAME = "StaffCeremony";
    public static final Duration LIFETIME = Duration.ofMinutes(5);

    @Id
    private String id;

    private Purpose purpose;
    private String staffLoginId;

    /** base64url. */
    private String challenge;

    /** The login's user handle, base64url; registration only. */
    private String userHandle;

    private Instant expiresAt;

    public enum Purpose {
        REGISTER,
        AUTHENTICATE
    }
}
