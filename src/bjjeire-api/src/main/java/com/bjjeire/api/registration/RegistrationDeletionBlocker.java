package com.bjjeire.api.registration;

import com.bjjeire.api.account.AccountDeletedBy;
import com.bjjeire.api.account.AccountDeletionBlocker;
import com.bjjeire.api.bjjeirecompetition.BjjEireCompetition;
import com.bjjeire.api.bjjeirecompetition.BjjEireCompetitionStatus;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

/**
 * An open sign-up keeps its account, whoever would delete it (#7027, #7034): the holder is told to cancel it first, and
 * the inactivity sweep waits until it closes.
 */
@Component
@RequiredArgsConstructor
class RegistrationDeletionBlocker implements AccountDeletionBlocker {
    /** Competitions whose sign-ups no longer hold an account. */
    private static final Set<BjjEireCompetitionStatus> OVER =
            Set.of(BjjEireCompetitionStatus.FINISHED, BjjEireCompetitionStatus.CANCELLED);

    private final MongoTemplate mongoTemplate;

    /**
     * Whether a sign-up still holds the account: awaiting payment or confirmed, in a competition that has not finished
     * or been cancelled. A confirmed sign-up stays active after its competition finishes, and one a result names can no
     * longer be cancelled (FR-026), so a finished competition must not keep a medallist from deleting their account
     * (FR-013). A sign-up whose competition cannot be found still blocks: the guard never fails open.
     */
    @Override
    public boolean blocks(String accountId, AccountDeletedBy deletedBy) {
        // Stored as a string; an ObjectId is matched too, so the guard never misses one.
        List<Object> ids =
                ObjectId.isValid(accountId) ? List.of(accountId, new ObjectId(accountId)) : List.of(accountId);
        Query active =
                Query.query(Criteria.where("accountId").in(ids).and("active").is(true));
        active.fields().include("competitionId");
        Set<String> competitionIds = new HashSet<>();
        for (Document signUp : mongoTemplate.find(active, Document.class, BjjEireCompetitionRegistration.ENTITY_NAME)) {
            Object competitionId = signUp.get("competitionId");
            if (competitionId == null) {
                return true;
            }
            competitionIds.add(String.valueOf(competitionId));
        }
        if (competitionIds.isEmpty()) {
            return false;
        }
        long over = mongoTemplate.count(
                Query.query(
                        Criteria.where("_id").in(competitionIds).and("status").in(OVER)),
                BjjEireCompetition.class);
        return over < competitionIds.size();
    }
}
