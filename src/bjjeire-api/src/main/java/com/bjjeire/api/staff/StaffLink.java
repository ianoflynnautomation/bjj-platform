package com.bjjeire.api.staff;

import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** A one-time link; only the token's SHA-256 is stored (specs/database-contracts/staff-link.md). */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(StaffLink.ENTITY_NAME)
public class StaffLink {
    public static final String ENTITY_NAME = "StaffLink";

    @Id
    private String id;

    private StaffLinkPurpose purpose;
    private String staffLoginId;
    private String supportGrantId;
    private String tokenHash;
    private Instant expiresAt;
    private Instant usedAt;
    private Instant createdAt;
}
