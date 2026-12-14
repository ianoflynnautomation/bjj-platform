package com.bjjeire.api.membership;

import com.bjjeire.api.audit.AuditAction;
import com.bjjeire.api.audit.AuditRecorder;
import com.bjjeire.api.common.ApiCache;
import com.bjjeire.api.common.GymLocations;
import com.bjjeire.api.common.PagedResponse;
import com.bjjeire.api.common.PagedResponses;
import com.bjjeire.api.common.PaginationRequest;
import com.bjjeire.api.common.Versions;
import com.bjjeire.api.organisation.LocationGuard;
import com.bjjeire.api.web.ApiProblems;
import com.bjjeire.api.web.FeatureFlag;
import com.bjjeire.api.web.FeatureFlagContext;
import com.bjjeire.api.web.FeatureFlagService;
import com.bjjeire.api.web.FeatureGuard;
import java.util.List;
import java.util.Set;
import org.bson.types.ObjectId;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

/** Stores plans. The public list is cached. Admin reads are not. */
@Service
public class MembershipPlanServiceImpl implements MembershipPlanService {
    private final MongoTemplate mongoTemplate;
    private final LocationGuard locationGuard;
    private final FeatureGuard featureGuard;
    private final FeatureFlagService featureFlags;
    private final GymLocations gymLocations;
    private final ApiCache apiCache;
    private final AuditRecorder auditRecorder;

    /** Wires the collaborators. */
    public MembershipPlanServiceImpl(
            MongoTemplate mongoTemplate,
            LocationGuard locationGuard,
            FeatureGuard featureGuard,
            FeatureFlagService featureFlags,
            GymLocations gymLocations,
            ApiCache apiCache,
            AuditRecorder auditRecorder) {
        this.mongoTemplate = mongoTemplate;
        this.locationGuard = locationGuard;
        this.featureGuard = featureGuard;
        this.featureFlags = featureFlags;
        this.gymLocations = gymLocations;
        this.apiCache = apiCache;
        this.auditRecorder = auditRecorder;
    }

    @Override
    public MembershipPlanDto create(SaveMembershipPlanCommand command) {
        check(command);
        MembershipPlan plan = copy(new MembershipPlan(), command);
        plan.setId(new ObjectId().toHexString());
        plan.setVersion(0L);
        mongoTemplate.insert(plan);
        apiCache.removeByTag(ApiCache.GYM_TAG);
        auditRecorder.record(AuditAction.Create, MembershipPlan.ENTITY_NAME, plan.getId(), 1);
        return toDto(plan);
    }

    @Override
    public MembershipPlanDto update(String id, SaveMembershipPlanCommand command) {
        MembershipPlan plan = require(id);
        Versions.requireMatch(command.version(), plan.getVersion());
        check(command);
        copy(plan, command);
        plan.setVersion(plan.getVersion() + 1);
        mongoTemplate.save(plan);
        apiCache.removeByTag(ApiCache.GYM_TAG);
        auditRecorder.record(AuditAction.Update, MembershipPlan.ENTITY_NAME, plan.getId(), 1);
        return toDto(plan);
    }

    @Override
    public MembershipPlanDto get(String id) {
        MembershipPlan plan = require(id);
        guardSeen(plan);
        return toDto(plan);
    }

    @Override
    public PagedResponse<MembershipPlanDto> adminList(PaginationRequest page) {
        Set<String> locations = gymLocations.openToStaff();
        if (locations.isEmpty()) {
            return PagedResponses.of(List.of(), page, 0);
        }
        Query query = Query.query(Criteria.where("locationIds").in(locations));
        return page(query, page);
    }

    @Override
    public PagedResponse<MembershipPlanDto> publicList(PaginationRequest page, String locationId) {
        if (locationId != null) {
            featureGuard.require(FeatureFlag.GYM, locationId);
        } else if (!featureFlags.isEnabled(FeatureFlag.GYM, FeatureFlagContext.anonymous())) {
            throw ApiProblems.notFound();
        }
        String key = "plans:" + page.page() + ":" + page.pageSize() + ":" + locationId;
        return apiCache.getOrCreate(ApiCache.GYM_TAG, key, () -> loadPublic(page, locationId));
    }

    private PagedResponse<MembershipPlanDto> loadPublic(PaginationRequest page, String locationId) {
        Criteria criteria = Criteria.where("active").is(true);
        if (locationId != null) {
            criteria = criteria.and("locationIds").is(locationId);
        }
        return page(Query.query(criteria), page);
    }

    private PagedResponse<MembershipPlanDto> page(Query query, PaginationRequest page) {
        long total = mongoTemplate.count(query, MembershipPlan.class);
        query.with(Sort.by("name"));
        query.skip((long) (page.page() - 1) * page.pageSize()).limit(page.pageSize());
        List<MembershipPlanDto> items = mongoTemplate.find(query, MembershipPlan.class).stream()
                .map(MembershipPlanServiceImpl::toDto)
                .toList();
        return PagedResponses.of(items, page, total);
    }

    private void check(SaveMembershipPlanCommand command) {
        requireKind(command.kind());
        for (String locationId : command.locationIds()) {
            locationGuard.requireOpen(locationId);
            featureGuard.require(FeatureFlag.GYM, locationId);
            locationGuard.requireReach(locationId);
        }
        for (PlanPrice price : command.prices()) {
            if (!command.locationIds().contains(price.locationId())) {
                throw ApiProblems.validation(
                        "Prices", "Each price names a location the plan is sold at.", "PRICE_LOCATION");
            }
            String currency = locationGuard.requireOpen(price.locationId()).currency();
            if (!currency.equals(price.currency())) {
                throw ApiProblems.validation(
                        "Prices", "The price currency must match the location.", "CURRENCY_MISMATCH");
            }
        }
    }

    private void guardSeen(MembershipPlan plan) {
        boolean reached = plan.getLocationIds().stream().anyMatch(this::reachable);
        if (!reached) {
            throw ApiProblems.forbiddenLocation();
        }
    }

    private boolean reachable(String locationId) {
        return locationGuard.reachable().map(ids -> ids.contains(locationId)).orElse(true);
    }

    private MembershipPlan require(String id) {
        MembershipPlan plan = mongoTemplate.findById(id, MembershipPlan.class);
        if (plan == null) {
            throw ApiProblems.notFound();
        }
        return plan;
    }

    private static void requireKind(String kind) {
        if (MembershipPlan.RECURRING.equals(kind)
                || MembershipPlan.FIXED_TERM.equals(kind)
                || MembershipPlan.CLASS_PACK.equals(kind)
                || MembershipPlan.DROP_IN.equals(kind)
                || MembershipPlan.FREE.equals(kind)) {
            return;
        }
        throw ApiProblems.validation("Kind", "Choose a plan kind.", "KIND_UNKNOWN");
    }

    private static MembershipPlan copy(MembershipPlan plan, SaveMembershipPlanCommand command) {
        plan.setName(command.name().trim());
        plan.setKind(command.kind());
        plan.setLocationIds(List.copyOf(command.locationIds()));
        plan.setPrices(List.copyOf(command.prices()));
        plan.setPeriod(command.period());
        plan.setTermPeriods(command.termPeriods());
        plan.setClassCount(command.classCount());
        plan.setSignUpFee(command.signUpFee());
        plan.setTrialDays(command.trialDays());
        plan.setAccessWindows(command.accessWindows() == null ? List.of() : List.copyOf(command.accessWindows()));
        plan.setAnyOpenHours(command.anyOpenHours());
        plan.setCancellation(command.cancellation());
        plan.setFreeze(command.freeze());
        plan.setActive(command.active());
        return plan;
    }

    static MembershipPlanDto toDto(MembershipPlan plan) {
        return new MembershipPlanDto(
                plan.getId(),
                plan.getName(),
                plan.getKind(),
                plan.getLocationIds(),
                plan.getPrices(),
                plan.getPeriod(),
                plan.getTermPeriods(),
                plan.getClassCount(),
                plan.getSignUpFee(),
                plan.getTrialDays(),
                plan.getAccessWindows(),
                plan.isAnyOpenHours(),
                plan.getCancellation(),
                plan.getFreeze(),
                plan.isActive(),
                plan.getVersion());
    }
}
