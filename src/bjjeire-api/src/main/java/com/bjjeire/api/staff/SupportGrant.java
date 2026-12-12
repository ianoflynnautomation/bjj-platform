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

/** An owner's time-limited grant of support access (specs/database-contracts/support-grant.md, FR-006). */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(SupportGrant.ENTITY_NAME)
public class SupportGrant {
    public static final String ENTITY_NAME = "SupportGrant";

    /** The longest a grant lasts (clarified 2026-12-04). */
    public static final Duration LONGEST = Duration.ofHours(8);

    @Id
    private String id;

    private String operatorEmail;
    private String reason;
    private String grantedBy;
    private Instant startsAt;
    private Instant endsAt;
    private Instant endedAt;
    private Instant createdAt;

    /** Whether the grant lets the operator act at {@code now}. */
    public boolean liveAt(Instant now) {
        return endedAt == null && endsAt != null && now.isBefore(endsAt);
    }
}
