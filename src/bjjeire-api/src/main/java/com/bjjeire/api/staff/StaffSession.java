package com.bjjeire.api.staff;

import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** One refresh token of a sign-in (specs/database-contracts/staff-session.md). */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(StaffSession.ENTITY_NAME)
public class StaffSession {
    public static final String ENTITY_NAME = "StaffSession";

    @Id
    private String id;

    private String family;
    private String staffLoginId;
    private String supportGrantId;
    private String refreshTokenHash;
    private Instant expiresAt;
    private Instant rotatedAt;
    private Instant revokedAt;
    private Instant createdAt;
}
