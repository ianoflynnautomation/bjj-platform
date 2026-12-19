package com.bjjeire.api.memberhealth;

import com.bjjeire.api.membership.Membership;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

/** Who member insights is about: a member holding a live membership. A cancelled or ended member is not. */
final class LiveMembers {

    /** Membership states that keep a member labelled. */
    static final List<String> LIVE_STATES =
            List.of(Membership.TRIAL, Membership.ACTIVE, Membership.FROZEN, Membership.PAST_DUE, Membership.CANCELLING);

    private LiveMembers() {}

    /** Those of {@code memberIds} holding at least one live membership. */
    static Set<String> among(MongoTemplate mongoTemplate, Collection<String> memberIds) {
        if (memberIds.isEmpty()) {
            return Set.of();
        }
        Query query = Query.query(
                Criteria.where("memberId").in(memberIds).and("state").in(LIVE_STATES));
        query.fields().include("memberId");
        return mongoTemplate.find(query, Membership.class).stream()
                .map(Membership::getMemberId)
                .collect(Collectors.toSet());
    }
}
