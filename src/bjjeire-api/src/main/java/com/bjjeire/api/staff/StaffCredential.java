package com.bjjeire.api.staff;

import java.time.Instant;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** A registered passkey (specs/database-contracts/staff-credential.md). Byte fields are base64url. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(StaffCredential.ENTITY_NAME)
public class StaffCredential {
    public static final String ENTITY_NAME = "StaffCredential";

    @Id
    private String id;

    private String staffLoginId;
    private String credentialId;
    private String userHandle;
    private String publicKey;
    private long signatureCount;
    private boolean uvInitialized;
    private boolean backupEligible;
    private boolean backupState;

    @Builder.Default
    private List<String> transports = List.of();

    private String attestationObject;
    private String attestationClientDataJson;
    private String label;
    private Instant createdAt;
    private Instant lastUsedAt;
}
