package com.bjjeire.api.staff;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/**
 * Rotating refresh tokens (specs/database-contracts/staff-session.md). Each refresh exchanges the token for a new one
 * in the same family; presenting an exchanged token again revokes the whole family.
 */
@Component
@RequiredArgsConstructor
class StaffSessions {
    /** How long a staff sign-in lasts before signing in again (ADR-0024: a competition day). */
    static final Duration STAFF_LIFETIME = Duration.ofHours(12);

    private final MongoTemplate mongoTemplate;
    private final Clock clock;

    /** A refresh token and the end of its family. */
    record Refresh(String token, Instant expiresAt, StaffSession session) {}

    /** Starts a staff sign-in. */
    Refresh startStaff(String staffLoginId) {
        return insert(
                UUID.randomUUID().toString(),
                staffLoginId,
                null,
                clock.instant().plus(STAFF_LIFETIME));
    }

    /** Starts a support sign-in that ends with the grant. */
    Refresh startSupport(SupportGrant grant) {
        return insert(UUID.randomUUID().toString(), null, grant.getId(), grant.getEndsAt());
    }

    /**
     * Exchanges a refresh token for the next one. Empty when it is unknown, expired, revoked, or already exchanged; in
     * the last case every token of its family is revoked.
     */
    Optional<Refresh> rotate(String token) {
        if (token == null || token.isBlank() || token.length() > 100) {
            return Optional.empty();
        }
        Instant now = clock.instant();
        String hash = StaffSecrets.sha256(token);
        StaffSession exchanged = mongoTemplate.findAndModify(
                Query.query(Criteria.where("refreshTokenHash")
                        .is(hash)
                        .and("rotatedAt")
                        .is(null)
                        .and("revokedAt")
                        .is(null)
                        .and("expiresAt")
                        .gt(now)),
                new Update().set("rotatedAt", now),
                FindAndModifyOptions.options().returnNew(true),
                StaffSession.class);
        if (exchanged == null) {
            StaffSession reused = mongoTemplate.findOne(
                    Query.query(Criteria.where("refreshTokenHash").is(hash)), StaffSession.class);
            if (reused != null && reused.getRotatedAt() != null) {
                revokeFamily(reused.getFamily());
            }
            return Optional.empty();
        }
        return Optional.of(insert(
                exchanged.getFamily(),
                exchanged.getStaffLoginId(),
                exchanged.getSupportGrantId(),
                exchanged.getExpiresAt()));
    }

    /** Ends the sign-in this token belongs to. Unknown tokens are ignored. */
    void end(String token) {
        if (token == null || token.isBlank() || token.length() > 100) {
            return;
        }
        StaffSession session = mongoTemplate.findOne(
                Query.query(Criteria.where("refreshTokenHash").is(StaffSecrets.sha256(token))), StaffSession.class);
        if (session != null) {
            revokeFamily(session.getFamily());
        }
    }

    /** Ends every sign-in of a login: it was removed. */
    void revokeLogin(String staffLoginId) {
        revoke(Criteria.where("staffLoginId").is(staffLoginId));
    }

    /** Ends every sign-in under a grant: it was ended. */
    void revokeGrant(String supportGrantId) {
        revoke(Criteria.where("supportGrantId").is(supportGrantId));
    }

    private void revokeFamily(String family) {
        revoke(Criteria.where("family").is(family));
    }

    private void revoke(Criteria which) {
        mongoTemplate.updateMulti(
                Query.query(which.and("revokedAt").is(null)),
                new Update().set("revokedAt", clock.instant()),
                StaffSession.class);
    }

    private Refresh insert(String family, String staffLoginId, String supportGrantId, Instant expiresAt) {
        String token = StaffSecrets.newToken();
        StaffSession session = mongoTemplate.insert(StaffSession.builder()
                .family(family)
                .staffLoginId(staffLoginId)
                .supportGrantId(supportGrantId)
                .refreshTokenHash(StaffSecrets.sha256(token))
                .expiresAt(expiresAt)
                .createdAt(clock.instant())
                .build());
        return new Refresh(token, expiresAt, session);
    }
}
