package com.bjjeire.api.membership;

import com.bjjeire.api.audit.AuditAction;
import com.bjjeire.api.audit.AuditLogEntry;
import com.bjjeire.api.organisation.LocationGuard;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/**
 * Dates the cancellations made before slice S10 stored {@code cancelledOn} (spec 010, retention reports). A membership
 * under notice was cancelled its notice before its last day. Any other is dated by its last audited change, else its
 * last day. A cancelled trial stays undated: it is not a cancellation. A second run changes nothing.
 */
@Component
@Slf4j
@RequiredArgsConstructor
@Order(3)
public class CancelledOnBackfill implements ApplicationRunner {
    private static final ZoneId FALLBACK_ZONE = ZoneId.of("Europe/Dublin");

    private final MongoTemplate mongoTemplate;
    private final LocationGuard locationGuard;

    @Override
    public void run(ApplicationArguments args) {
        if (args.containsOption("validate") || args.containsOption("help")) {
            return;
        }
        backfill();
    }

    /** Dates every undated cancellation it can. Returns how many it dated. */
    public int backfill() {
        Query undated = Query.query(Criteria.where("state")
                .in(Membership.CANCELLING, Membership.CANCELLED)
                .and("cancelledOn")
                .is(null));
        Map<String, MembershipPlan> plans = new HashMap<>();
        Map<String, ZoneId> zones = locationGuard.zones();
        int dated = 0;
        for (Membership membership : mongoTemplate.find(undated, Membership.class)) {
            MembershipPlan plan = plans.computeIfAbsent(
                    membership.getPlanId(), id -> mongoTemplate.findById(id, MembershipPlan.class));
            LocalDate day = cancelledOn(membership, plan, zones);
            if (day == null) {
                continue;
            }
            mongoTemplate.updateFirst(
                    Query.query(Criteria.where("_id")
                            .is(membership.getId())
                            .and("cancelledOn")
                            .is(null)),
                    new Update().set("cancelledOn", day),
                    Membership.class);
            dated++;
        }
        if (dated > 0) {
            log.info("Dated {} cancellations made before the cancel day was stored", dated);
        }
        return dated;
    }

    private LocalDate cancelledOn(Membership membership, MembershipPlan plan, Map<String, ZoneId> zones) {
        int notice = plan == null || plan.getCancellation() == null
                ? 0
                : plan.getCancellation().noticeDays();
        if (Membership.CANCELLING.equals(membership.getState()) && membership.getEndsOn() != null && notice > 0) {
            return membership.getEndsOn().minusDays(notice);
        }
        if (cancelledTrial(membership, plan)) {
            return null;
        }
        AuditLogEntry last = mongoTemplate.findOne(
                Query.query(Criteria.where("entityType")
                                .is(Membership.ENTITY_NAME)
                                .and("entityId")
                                .is(membership.getId())
                                .and("action")
                                .is(AuditAction.Update))
                        .with(Sort.by(Sort.Direction.DESC, "timestampUtc"))
                        .limit(1),
                AuditLogEntry.class);
        if (last != null && last.getTimestampUtc() != null) {
            ZoneId zone = zones.getOrDefault(membership.getSoldAtLocationId(), FALLBACK_ZONE);
            return LocalDate.ofInstant(last.getTimestampUtc(), zone);
        }
        return membership.getEndsOn();
    }

    /** A trial cancelled during its trial: its last day falls within the plan's trial days. */
    private static boolean cancelledTrial(Membership membership, MembershipPlan plan) {
        return plan != null
                && plan.getTrialDays() > 0
                && membership.getStartsOn() != null
                && membership.getEndsOn() != null
                && !membership.getEndsOn().isAfter(membership.getStartsOn().plusDays(plan.getTrialDays()));
    }
}
