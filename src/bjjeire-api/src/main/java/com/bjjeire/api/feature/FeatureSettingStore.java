package com.bjjeire.api.feature;

import com.bjjeire.api.audit.AuditInfoProvider;
import com.bjjeire.api.web.ApiProblems;
import com.bjjeire.api.web.ProblemTypes;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/** Creates and replaces one feature switch at the version the caller read. */
@Component
@RequiredArgsConstructor
public class FeatureSettingStore {
    static final String STALE = "This feature was changed by someone else. Reload and try again.";

    private final MongoTemplate mongoTemplate;
    private final AuditInfoProvider auditInfo;
    private final Clock clock;

    /**
     * Inserts version 1. A switch that already exists is a conflict, not a second row.
     *
     * @param feature wire name
     * @param scope stored scope
     * @param locationIds chosen locations
     * @param agent whether the agent is on
     * @param readOnlyUntil downgrade window, or null
     * @return the inserted document
     */
    public FeatureSetting create(
            String feature, String scope, List<String> locationIds, boolean agent, Instant readOnlyUntil) {
        FeatureSetting created = FeatureSetting.builder()
                .feature(feature)
                .scope(scope)
                .locationIds(locationIds)
                .agent(agent)
                .readOnlyUntil(readOnlyUntil)
                .updatedBy(auditInfo.currentUser())
                .updatedAt(clock.instant())
                .version(1L)
                .build();
        try {
            return mongoTemplate.insert(created);
        } catch (DuplicateKeyException duplicate) {
            throw ApiProblems.conflict(ProblemTypes.CONFLICT, STALE);
        }
    }

    /**
     * Replaces the switch when {@code version} is still current.
     *
     * @param feature wire name
     * @param scope stored scope
     * @param locationIds chosen locations
     * @param agent whether the agent is on
     * @param version the version the caller read
     * @param readOnlyUntil downgrade window, or null
     * @return the updated document
     */
    public FeatureSetting replace(
            String feature,
            String scope,
            List<String> locationIds,
            boolean agent,
            long version,
            Instant readOnlyUntil) {
        Query query =
                Query.query(Criteria.where("feature").is(feature).and("version").is(version));
        Update update = new Update()
                .set("scope", scope)
                .set("locationIds", locationIds)
                .set("agent", agent)
                .set("readOnlyUntil", readOnlyUntil)
                .set("updatedBy", auditInfo.currentUser())
                .set("updatedAt", clock.instant())
                .inc("version", 1);
        FeatureSetting saved = mongoTemplate.findAndModify(
                query, update, FindAndModifyOptions.options().returnNew(true), FeatureSetting.class);
        if (saved == null) {
            throw ApiProblems.conflict(ProblemTypes.CONFLICT, STALE);
        }
        return saved;
    }
}
