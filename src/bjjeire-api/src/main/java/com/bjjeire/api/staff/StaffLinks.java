package com.bjjeire.api.staff;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/** One-time links (specs/database-contracts/staff-link.md): issued once, stored hashed, redeemed once. */
@Component
@RequiredArgsConstructor
class StaffLinks {
    private final MongoTemplate mongoTemplate;
    private final Clock clock;

    /** Stores a new link and returns its token, which only the mail carries. */
    String create(StaffLinkPurpose purpose, String staffLoginId, String supportGrantId, Instant expiresAt) {
        String token = StaffSecrets.newToken();
        mongoTemplate.insert(StaffLink.builder()
                .purpose(purpose)
                .staffLoginId(staffLoginId)
                .supportGrantId(supportGrantId)
                .tokenHash(StaffSecrets.sha256(token))
                .expiresAt(expiresAt)
                .createdAt(clock.instant())
                .build());
        return token;
    }

    /** A link for a login, valid for its purpose's lifetime. */
    String create(StaffLinkPurpose purpose, String staffLoginId) {
        return create(purpose, staffLoginId, null, clock.instant().plus(purpose.lifetime()));
    }

    /** Marks the link used and returns it, if the token names an unused link that has not expired. Atomic. */
    Optional<StaffLink> redeem(String token) {
        if (token == null || token.isBlank() || token.length() > 100) {
            return Optional.empty();
        }
        Instant now = clock.instant();
        Query unused = Query.query(Criteria.where("tokenHash")
                .is(StaffSecrets.sha256(token))
                .and("usedAt")
                .is(null)
                .and("expiresAt")
                .gt(now));
        return Optional.ofNullable(mongoTemplate.findAndModify(
                unused,
                new Update().set("usedAt", now),
                FindAndModifyOptions.options().returnNew(true),
                StaffLink.class));
    }

    /** Voids the login's invitations that were never used: a new one replaces them. */
    void deleteUnusedInvites(String staffLoginId) {
        mongoTemplate.remove(
                Query.query(Criteria.where("staffLoginId")
                        .is(staffLoginId)
                        .and("purpose")
                        .is(StaffLinkPurpose.INVITE)
                        .and("usedAt")
                        .is(null)),
                StaffLink.class);
    }
}
