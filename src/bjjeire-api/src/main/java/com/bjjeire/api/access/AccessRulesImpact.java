package com.bjjeire.api.access;

import com.bjjeire.api.feature.FeatureOffImpact;
import com.bjjeire.api.membership.MembershipPlan;
import com.bjjeire.api.web.FeatureFlag;
import java.util.List;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

/** Warns an owner who narrows facility access that the rules stop and the log stays. */
@Component
public class AccessRulesImpact implements FeatureOffImpact {
    static final String MESSAGE =
            "Access rules stop being checked at the locations you switch off. The access log is kept.";

    private final MongoTemplate mongoTemplate;

    public AccessRulesImpact(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public String feature() {
        return FeatureFlag.FACILITY_ACCESS.wireName();
    }

    @Override
    public List<String> impactOf(String nextScope, List<String> locationIds) {
        if (!hasEvents(nextScope, locationIds) && !hasWindows(nextScope, locationIds)) {
            return List.of();
        }
        return List.of(MESSAGE);
    }

    private boolean hasEvents(String nextScope, List<String> locationIds) {
        return mongoTemplate.exists(Query.query(outside(nextScope, locationIds, "locationId")), AccessEvent.class);
    }

    private boolean hasWindows(String nextScope, List<String> locationIds) {
        Criteria windows = Criteria.where("accessWindows.0").exists(true);
        if (!"off".equals(nextScope)) {
            windows = new Criteria()
                    .andOperator(
                            windows, Criteria.where("accessWindows.locationId").nin(kept(locationIds)));
        }
        return mongoTemplate.exists(Query.query(windows), MembershipPlan.class);
    }

    private static Criteria outside(String nextScope, List<String> locationIds, String field) {
        if ("off".equals(nextScope)) {
            return new Criteria();
        }
        return Criteria.where(field).nin(kept(locationIds));
    }

    private static List<String> kept(List<String> locationIds) {
        return locationIds == null ? List.of() : locationIds;
    }
}
