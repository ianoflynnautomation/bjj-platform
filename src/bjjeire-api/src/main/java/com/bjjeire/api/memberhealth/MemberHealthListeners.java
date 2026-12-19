package com.bjjeire.api.memberhealth;

import com.bjjeire.api.member.MemberErased;
import org.springframework.context.annotation.Profile;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/** Erasure removes a member's health record and its history (spec 010 slice S12). Idempotent. */
@Component
@Profile("!seeder")
class MemberHealthListeners {
    private final MongoTemplate mongoTemplate;

    MemberHealthListeners(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    /** @param event the erased member */
    @ApplicationModuleListener
    public void onMemberErased(MemberErased event) {
        mongoTemplate.remove(Query.query(Criteria.where("memberId").is(event.memberId())), MemberHealth.class);
    }
}
