package com.bjjeire.api.membership;

import com.bjjeire.api.audit.AuditAction;
import com.bjjeire.api.audit.AuditRecorder;
import com.bjjeire.api.billing.Payment;
import com.bjjeire.api.common.PagedResponse;
import com.bjjeire.api.common.PagedResponses;
import com.bjjeire.api.common.PaginationRequest;
import com.bjjeire.api.common.StaffAccess;
import com.bjjeire.api.common.Versions;
import com.bjjeire.api.member.Member;
import com.bjjeire.api.member.MemberDto;
import com.bjjeire.api.member.MemberMapper;
import com.bjjeire.api.member.Payer;
import com.bjjeire.api.organisation.LocationGuard;
import com.bjjeire.api.organisation.LocationGuard.HostingLocation;
import com.bjjeire.api.web.ApiProblems;
import com.bjjeire.api.web.FeatureFlag;
import com.bjjeire.api.web.FeatureFlagContext;
import com.bjjeire.api.web.FeatureFlagService;
import com.bjjeire.api.web.FeatureGuard;
import com.bjjeire.api.web.ProblemTypes;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import org.bson.types.ObjectId;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionOperations;

/** Opens memberships and records hand payments. Card charging waits for billing. */
@Slf4j
@Service
public class MembershipServiceImpl implements MembershipService {
    private final MongoTemplate mongoTemplate;
    private final LocationGuard locationGuard;
    private final FeatureGuard featureGuard;
    private final FeatureFlagService featureFlags;
    private final AuditRecorder auditRecorder;
    private final ApplicationEventPublisher events;
    private final TransactionOperations transactions;
    private final Clock clock;

    /** Wires the collaborators. */
    public MembershipServiceImpl(
            MongoTemplate mongoTemplate,
            LocationGuard locationGuard,
            FeatureGuard featureGuard,
            FeatureFlagService featureFlags,
            AuditRecorder auditRecorder,
            ApplicationEventPublisher events,
            TransactionOperations transactions,
            Clock clock) {
        this.mongoTemplate = mongoTemplate;
        this.locationGuard = locationGuard;
        this.featureGuard = featureGuard;
        this.featureFlags = featureFlags;
        this.auditRecorder = auditRecorder;
        this.events = events;
        this.transactions = transactions;
        this.clock = clock;
    }

    @Override
    public MembershipDto open(OpenMembershipCommand command) {
        HostingLocation location = guardLocation(command.soldAtLocationId());
        MembershipPlan plan = requireActivePlan(command.planId(), location.id());
        Member member = requireMember(command.memberId());
        locationGuard.requireReach(member.getHomeLocationId());
        LocalDate starts = startsOn(command.startsOn(), location.id());
        boolean billing = featureFlags.isEnabled(FeatureFlag.BILLING, FeatureFlagContext.at(location.id()));
        PlanPrice price = priceFor(plan, location);
        Membership membership = newMembership(member, plan, location, starts, billing);
        mongoTemplate.insert(membership);
        activate(member.getId());
        if (!billing) {
            mongoTemplate.insert(pending(membership, price));
        }
        membership = settleTrial(membership);
        publish(membership.getId());
        auditRecorder.record(AuditAction.Create, Membership.ENTITY_NAME, membership.getId(), 1);
        return toDto(membership);
    }

    @Override
    public void openSold(String membershipId, String memberId, String planId, String locationId) {
        if (mongoTemplate.exists(Query.query(Criteria.where("_id").is(membershipId)), Membership.class)) {
            return;
        }
        Member member = mongoTemplate.findById(memberId, Member.class);
        MembershipPlan plan = mongoTemplate.findById(planId, MembershipPlan.class);
        if (member == null || Member.DELETED.equals(member.getState()) || plan == null) {
            log.warn(
                    "A desk sale paid for membership {} of member {}, who or whose plan is gone",
                    membershipId,
                    memberId);
            return;
        }
        HostingLocation location = locationGuard.requireUsable(locationId, locationId);
        Membership membership = newMembership(member, plan, location, today(locationId), false);
        membership.setId(membershipId);
        membership.setState(Membership.ACTIVE);
        membership.setEndsOn(null);
        membership.setNextBillingOn(null);
        // Runs in the sale listener's transaction: a duplicate key aborts it, and the registry's retry finds it above.
        mongoTemplate.insert(membership);
        activate(member.getId());
        publish(membershipId);
        auditRecorder.record(AuditAction.Create, Membership.ENTITY_NAME, membershipId, 1);
    }

    @Override
    public PagedResponse<MembershipDto> list(PaginationRequest page, String memberId, Collection<String> locationIds) {
        if (locationIds.isEmpty()) {
            return PagedResponses.of(List.of(), page, 0);
        }
        Criteria criteria = Criteria.where("soldAtLocationId").in(locationIds);
        if (memberId != null) {
            criteria = criteria.and("memberId").is(memberId);
        }
        Query query = Query.query(criteria);
        long total = mongoTemplate.count(query, Membership.class);
        query.with(Sort.by("startsOn"));
        query.skip((long) (page.page() - 1) * page.pageSize()).limit(page.pageSize());
        List<MembershipDto> items = mongoTemplate.find(query, Membership.class).stream()
                .map(this::settleTrial)
                .map(MembershipServiceImpl::toDto)
                .toList();
        return PagedResponses.of(items, page, total);
    }

    @Override
    public MembershipDto freeze(String id, long version) {
        Membership membership = require(id);
        MembershipPlan plan = requirePlan(membership.getPlanId());
        if (plan.getFreeze() != null && !plan.getFreeze().allowed()) {
            throw refused();
        }
        return move(membership, version, Membership.FROZEN, plan.getKind(), null);
    }

    @Override
    public MembershipDto thaw(String id, long version) {
        Membership membership = require(id);
        return move(
                membership,
                version,
                Membership.ACTIVE,
                requirePlan(membership.getPlanId()).getKind(),
                null);
    }

    @Override
    public MembershipDto change(String id, ChangeMembershipCommand command) {
        Membership membership = require(id);
        guard(membership);
        Versions.requireMatch(command.version(), membership.getVersion());
        MembershipPlan plan = requireActivePlan(command.planId(), membership.getSoldAtLocationId());
        membership.setPlanId(plan.getId());
        if (MembershipPlan.CLASS_PACK.equals(plan.getKind())) {
            membership.setClassesLeft(plan.getClassCount());
        }
        membership.setVersion(command.version() + 1);
        return stored(membership);
    }

    @Override
    public MembershipDto cancel(String id, long version) {
        Membership membership = require(id);
        MembershipPlan plan = requirePlan(membership.getPlanId());
        boolean trial = Membership.TRIAL.equals(membership.getState());
        int notice = plan.getCancellation() == null ? 0 : plan.getCancellation().noticeDays();
        String target = !trial && Membership.ACTIVE.equals(membership.getState()) && notice > 0
                ? Membership.CANCELLING
                : Membership.CANCELLED;
        LocalDate today = today(membership.getSoldAtLocationId());
        LocalDate ends =
                Membership.CANCELLING.equals(target) ? today.plusDays(notice) : trial ? today : membership.getEndsOn();
        if (!trial && membership.getCancelledOn() == null) {
            membership.setCancelledOn(today);
        }
        return move(membership, version, target, plan.getKind(), ends);
    }

    @Override
    public ManualPaymentDto recordPayment(String memberId, RecordPaymentCommand command) {
        Membership membership = require(command.membershipId());
        if (!memberId.equals(membership.getMemberId())) {
            throw ApiProblems.notFound();
        }
        guard(membership);
        if (featureFlags.isEnabled(FeatureFlag.BILLING, FeatureFlagContext.at(membership.getSoldAtLocationId()))) {
            throw ApiProblems.conflict(
                    ProblemTypes.BILLING_ON, "Billing is on at this location. Record the payment there.");
        }
        if (!Payment.handMethod(command.method())) {
            throw ApiProblems.validation(
                    "Method", "Record cash, a bank transfer, or another hand method.", "METHOD_NOT_MANUAL");
        }
        Payment payment = pendingFor(membership.getId());
        payment.setMethod(command.method());
        payment.setAmount(command.amount());
        payment.setAt(paidAt(command.paidOn(), membership.getSoldAtLocationId()));
        payment.setRecordedBy(
                StaffAccess.current().map(StaffAccess::staffLoginId).orElse(null));
        payment.setStatus(Payment.SUCCEEDED);
        payment.setVersion(payment.getVersion() + 1);
        mongoTemplate.save(payment);
        if (Membership.PAST_DUE.equals(membership.getState())) {
            move(
                    membership,
                    membership.getVersion(),
                    Membership.ACTIVE,
                    requirePlan(membership.getPlanId()).getKind(),
                    membership.getEndsOn());
        }
        auditRecorder.record(AuditAction.PaymentRecorded, Payment.ENTITY_NAME, payment.getId(), 1);
        return toDto(payment);
    }

    @Override
    public List<String> pendingMemberIds(Collection<String> locationIds) {
        if (locationIds.isEmpty()) {
            return List.of();
        }
        Query query = Query.query(Criteria.where("status")
                .is(Payment.PENDING)
                .and("processor")
                .is(Payment.PROCESSOR_NONE)
                .and("locationId")
                .in(locationIds));
        return mongoTemplate.find(query, Payment.class).stream()
                .map(Payment::getMemberId)
                .distinct()
                .toList();
    }

    @Override
    public List<MembershipDto> mine(String athleteId) {
        Member member = linked(athleteId);
        if (member == null) {
            return List.of();
        }
        featureGuard.require(FeatureFlag.GYM, member.getHomeLocationId());
        return mongoTemplate.find(Query.query(Criteria.where("memberId").is(member.getId())), Membership.class).stream()
                .map(this::settleTrial)
                .map(MembershipServiceImpl::toDto)
                .toList();
    }

    @Override
    public List<MemberDto> family(String athleteId) {
        Member caller = linked(athleteId);
        Set<String> ids = new LinkedHashSet<>();
        if (caller != null) {
            featureGuard.require(FeatureFlag.GYM, caller.getHomeLocationId());
            ids.addAll(familyIds(caller.getId()));
        }
        // A parent who pays but does not train has no member record: their payer names the members (#9212).
        for (Payer payer :
                mongoTemplate.find(Query.query(Criteria.where("athleteId").is(athleteId)), Payer.class)) {
            if (payer.getMemberIds() != null) {
                ids.addAll(payer.getMemberIds());
            }
        }
        if (ids.isEmpty()) {
            return List.of();
        }
        Query query = Query.query(Criteria.where("_id").in(ids).and("state").ne(Member.DELETED));
        return mongoTemplate.find(query, Member.class).stream()
                .map(MemberMapper::toDto)
                .toList();
    }

    private MembershipDto move(Membership membership, long version, String target, String planKind, LocalDate endsOn) {
        guard(membership);
        if (!MembershipTransitions.allowed(membership.getState(), target, planKind)) {
            throw refused();
        }
        Versions.requireMatch(version, membership.getVersion());
        membership.setState(target);
        membership.setEndsOn(endsOn);
        membership.setVersion(version + 1);
        return stored(membership);
    }

    private MembershipDto stored(Membership membership) {
        mongoTemplate.save(membership);
        publish(membership.getId());
        auditRecorder.record(AuditAction.Update, Membership.ENTITY_NAME, membership.getId(), 1);
        return toDto(membership);
    }

    private Membership newMembership(
            Member member, MembershipPlan plan, HostingLocation location, LocalDate starts, boolean billing) {
        boolean trial = plan.getTrialDays() > 0;
        String state = trial ? Membership.TRIAL : Membership.ACTIVE;
        Integer classesLeft = MembershipPlan.CLASS_PACK.equals(plan.getKind()) ? plan.getClassCount() : null;
        return Membership.builder()
                .id(new ObjectId().toHexString())
                .memberId(member.getId())
                .planId(plan.getId())
                .soldAtLocationId(location.id())
                .startsOn(starts)
                .endsOn(trial ? starts.plusDays(plan.getTrialDays()) : null)
                .state(state)
                .classesLeft(classesLeft)
                .nextBillingOn(firstBilling(plan, starts, trial, billing))
                .billingMode(billing ? Membership.PROCESSOR : Membership.MANUAL)
                .version(0L)
                .build();
    }

    private static Payment pending(Membership membership, PlanPrice price) {
        return Payment.builder()
                .id(new ObjectId().toHexString())
                .membershipId(membership.getId())
                .memberId(membership.getMemberId())
                .locationId(membership.getSoldAtLocationId())
                .processor(Payment.PROCESSOR_NONE)
                .amount(price.amount())
                .currency(price.currency())
                .status(Payment.PENDING)
                .version(0L)
                .build();
    }

    private void activate(String memberId) {
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(memberId).and("state").ne(Member.DELETED)),
                Update.update("state", Member.ACTIVE),
                Member.class);
    }

    private HostingLocation guardLocation(String locationId) {
        HostingLocation location = locationGuard.requireOpen(locationId);
        featureGuard.require(FeatureFlag.GYM, location.id());
        locationGuard.requireReach(location.id());
        return location;
    }

    private void guard(Membership membership) {
        guardLocation(membership.getSoldAtLocationId());
    }

    private MembershipPlan requireActivePlan(String planId, String locationId) {
        MembershipPlan plan = requirePlan(planId);
        if (!plan.isActive()
                || plan.getLocationIds() == null
                || !plan.getLocationIds().contains(locationId)) {
            throw ApiProblems.notFound();
        }
        return plan;
    }

    private MembershipPlan requirePlan(String planId) {
        MembershipPlan plan = mongoTemplate.findById(planId, MembershipPlan.class);
        if (plan == null) {
            throw ApiProblems.notFound();
        }
        return plan;
    }

    private Member requireMember(String memberId) {
        Member member = mongoTemplate.findById(memberId, Member.class);
        if (member == null || Member.DELETED.equals(member.getState())) {
            throw ApiProblems.notFound();
        }
        return member;
    }

    private Membership require(String id) {
        Membership membership = mongoTemplate.findById(id, Membership.class);
        if (membership == null) {
            throw ApiProblems.notFound();
        }
        return settleTrial(membership);
    }

    /** Moves a trial to active once its end day has arrived. A trial that is still running is unchanged. */
    private Membership settleTrial(Membership membership) {
        if (!Membership.TRIAL.equals(membership.getState()) || membership.getEndsOn() == null) {
            return membership;
        }
        if (today(membership.getSoldAtLocationId()).isBefore(membership.getEndsOn())) {
            return membership;
        }
        membership.setState(Membership.ACTIVE);
        membership.setEndsOn(null);
        membership.setVersion(membership.getVersion() + 1);
        mongoTemplate.save(membership);
        publish(membership.getId());
        auditRecorder.record(AuditAction.Update, Membership.ENTITY_NAME, membership.getId(), 1);
        return membership;
    }

    private Payment pendingFor(String membershipId) {
        Payment payment = mongoTemplate.findOne(
                Query.query(Criteria.where("membershipId")
                        .is(membershipId)
                        .and("status")
                        .is(Payment.PENDING)),
                Payment.class);
        if (payment == null) {
            throw ApiProblems.notFound();
        }
        return payment;
    }

    private PlanPrice priceFor(MembershipPlan plan, HostingLocation location) {
        if (plan.getPrices() == null) {
            throw ApiProblems.validation("Prices", "Add a price for this location.", "PRICE_REQUIRED");
        }
        for (PlanPrice price : plan.getPrices()) {
            if (location.id().equals(price.locationId())) {
                if (!location.currency().equals(price.currency())) {
                    throw ApiProblems.validation(
                            "Prices", "The price currency must match the location.", "CURRENCY_MISMATCH");
                }
                return price;
            }
        }
        throw ApiProblems.validation("Prices", "Add a price for this location.", "PRICE_REQUIRED");
    }

    private LocalDate startsOn(String raw, String locationId) {
        if (raw == null || raw.isBlank()) {
            return today(locationId);
        }
        return parseDate(raw, "StartsOn");
    }

    private java.time.Instant paidAt(String raw, String locationId) {
        return parseDate(raw, "PaidOn")
                .atStartOfDay(locationGuard.zoneOf(locationId))
                .toInstant();
    }

    private static LocalDate parseDate(String raw, String field) {
        try {
            return LocalDate.parse(raw);
        } catch (DateTimeParseException exception) {
            throw ApiProblems.validation(field, "Use a date.", "DATE_INVALID");
        }
    }

    private LocalDate today(String locationId) {
        return LocalDate.now(clock.withZone(locationGuard.zoneOf(locationId)));
    }

    /**
     * With Billing on, the billing run raises the first period on its start (after a trial, on the trial's end) and the
     * join raises it at once; any paid plan is billed. With Billing off, the next hand payment is due a period on.
     */
    private static LocalDate firstBilling(MembershipPlan plan, LocalDate starts, boolean trial, boolean billing) {
        if (!billing) {
            return nextBilling(plan, starts);
        }
        if (MembershipPlan.FREE.equals(plan.getKind())) {
            return null;
        }
        return trial ? starts.plusDays(plan.getTrialDays()) : starts;
    }

    private static LocalDate nextBilling(MembershipPlan plan, LocalDate starts) {
        if (!MembershipPlan.RECURRING.equals(plan.getKind()) || plan.getPeriod() == null) {
            return null;
        }
        return switch (plan.getPeriod()) {
            case MembershipPlan.WEEK -> starts.plusWeeks(1);
            case MembershipPlan.YEAR -> starts.plusYears(1);
            default -> starts.plusMonths(1);
        };
    }

    private Member linked(String athleteId) {
        return mongoTemplate.findOne(
                Query.query(
                        Criteria.where("athleteId").is(athleteId).and("state").ne(Member.DELETED)),
                Member.class);
    }

    private Set<String> familyIds(String memberId) {
        Set<String> ids = new LinkedHashSet<>();
        Query payers = Query.query(new Criteria()
                .orOperator(
                        Criteria.where("memberId").is(memberId),
                        Criteria.where("memberIds").is(memberId)));
        for (Payer payer : mongoTemplate.find(payers, Payer.class)) {
            if (payer.getMemberIds() != null) {
                ids.addAll(payer.getMemberIds());
            }
        }
        Query wards = Query.query(Criteria.where("guardianIds").is(memberId));
        for (Member ward : mongoTemplate.find(wards, Member.class)) {
            ids.add(ward.getId());
        }
        return ids;
    }

    private void publish(String membershipId) {
        transactions.executeWithoutResult(status -> events.publishEvent(new MembershipChanged(membershipId)));
    }

    private static org.springframework.web.server.ResponseStatusException refused() {
        return ApiProblems.conflict(ProblemTypes.MEMBERSHIP_TRANSITION, "That membership change is not allowed.");
    }

    private static MembershipDto toDto(Membership membership) {
        return new MembershipDto(
                membership.getId(),
                membership.getMemberId(),
                membership.getPlanId(),
                membership.getSoldAtLocationId(),
                membership.getStartsOn(),
                membership.getEndsOn(),
                membership.getState(),
                membership.getClassesLeft(),
                membership.getNextBillingOn(),
                membership.getBillingMode(),
                membership.getVersion());
    }

    private static ManualPaymentDto toDto(Payment payment) {
        return new ManualPaymentDto(
                payment.getId(),
                payment.getMembershipId(),
                payment.getMemberId(),
                payment.getLocationId(),
                payment.getProcessor(),
                payment.getMethod(),
                payment.getAmount(),
                payment.getCurrency(),
                payment.getStatus(),
                payment.getAt(),
                payment.getVersion());
    }
}
