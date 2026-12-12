package com.bjjeire.api.staff;

import com.bjjeire.api.common.StaffRole;
import java.time.Instant;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** A staff member of the organisation (specs/database-contracts/staff-login.md, ADR-0024). */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(StaffLogin.ENTITY_NAME)
public class StaffLogin {
    public static final String ENTITY_NAME = "StaffLogin";

    /** {@code createdBy} of the first owner, invited by the start-up move (#9132). */
    public static final String BOOTSTRAP = "BOOTSTRAP";

    @Id
    private String id;

    private String email;
    private String displayName;
    private StaffRole role;

    @Builder.Default
    private List<String> locationIds = List.of();

    @Builder.Default
    private StaffLoginState state = StaffLoginState.INVITED;

    @Builder.Default
    private long securityVersion = 0L;

    /** The WebAuthn user handle, base64url, set on first passkey registration. */
    private String userHandle;

    /** Bumped on every active owner when an owner is demoted or removed, so two such changes conflict (FR-002). */
    @Builder.Default
    private long ownerGuard = 0L;

    @Builder.Default
    private Long version = 0L;

    private Instant createdAt;
    private String createdBy;
    private Instant removedAt;
}
