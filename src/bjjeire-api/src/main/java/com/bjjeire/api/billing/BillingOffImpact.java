package com.bjjeire.api.billing;

import com.bjjeire.api.feature.FeatureOffImpact;
import com.bjjeire.api.membership.Membership;
import com.bjjeire.api.web.FeatureFlag;
import java.util.List;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

/**
 * Warns an owner who narrows Billing where members pay automatically: their charges stop at the locations switched off.
 * Invoices, payments and saved methods are kept (ADR-0032: switching off never deletes).
 */
@Component
public class BillingOffImpact implements FeatureOffImpact {
    private final MongoTemplate mongoTemplate;

    public BillingOffImpact(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public String feature() {
        return FeatureFlag.BILLING.wireName();
    }

    @Override
    public List<String> impactOf(String nextScope, List<String> locationIds) {
        Criteria autopay = Criteria.where("billingMode")
                .is(Membership.PROCESSOR)
                .and("state")
                .in(Membership.TRIAL, Membership.ACTIVE, Membership.CANCELLING, Membership.PAST_DUE, Membership.FROZEN);
        if (!"off".equals(nextScope)) {
            autopay = autopay.and("soldAtLocationId").nin(locationIds == null ? List.of() : locationIds);
        }
        long count = mongoTemplate.count(Query.query(autopay), Membership.class);
        if (count == 0) {
            return List.of();
        }
        String memberships = count == 1 ? "1 membership is" : count + " memberships are";
        return List.of(memberships + " paid automatically at the locations you switch off. Their charges stop;"
                + " record their payments by hand from then on. Invoices and payments are kept.");
    }
}
