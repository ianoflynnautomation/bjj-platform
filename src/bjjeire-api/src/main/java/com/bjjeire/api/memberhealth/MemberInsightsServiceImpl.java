package com.bjjeire.api.memberhealth;

import com.bjjeire.api.member.Member;
import com.bjjeire.api.memberhealth.MemberInsightsDtos.HealthDraftDto;
import com.bjjeire.api.memberhealth.MemberInsightsDtos.HealthHistoryDto;
import com.bjjeire.api.memberhealth.MemberInsightsDtos.HealthReasonDto;
import com.bjjeire.api.memberhealth.MemberInsightsDtos.MemberHealthDto;
import com.bjjeire.api.memberhealth.MemberInsightsDtos.MemberHealthRowDto;
import com.bjjeire.api.memberhealth.MemberInsightsDtos.MemberInsightsCountsDto;
import com.bjjeire.api.memberhealth.MemberInsightsDtos.MemberInsightsDto;
import com.bjjeire.api.memberhealth.MemberInsightsDtos.MemberInsightsLookBackDto;
import com.bjjeire.api.membership.Membership;
import com.bjjeire.api.organisation.LocationGuard;
import com.bjjeire.api.organisation.OrganisationIds;
import com.bjjeire.api.organisation.OrganisationSettings;
import com.bjjeire.api.web.ApiProblems;
import com.bjjeire.api.web.FeatureFlagService;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.context.annotation.Profile;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

/**
 * Reads what the nightly run wrote (spec 010 slice S12). Scope follows the dashboard's: a named location must be open
 * (else 404) and reachable (else 403 {@code reason} {@code location}); without one, every open location the caller
 * works at.
 */
@Service
@Profile("!seeder")
public class MemberInsightsServiceImpl implements MemberInsightsService {
    static final String TEMPLATE = "template";
    static final int LOOK_BACK_FROM_DAYS = 180;
    static final int LOOK_BACK_TO_DAYS = 90;
    static final int CANCELLED_WITHIN_DAYS = 90;

    private final MongoTemplate mongoTemplate;
    private final FeatureFlagService featureFlags;
    private final LocationGuard locationGuard;
    private final Clock clock;

    /** Wires the collaborators. */
    public MemberInsightsServiceImpl(
            MongoTemplate mongoTemplate, FeatureFlagService featureFlags, LocationGuard locationGuard, Clock clock) {
        this.mongoTemplate = mongoTemplate;
        this.featureFlags = featureFlags;
        this.locationGuard = locationGuard;
        this.clock = clock;
    }

    @Override
    public MemberInsightsDto list(String locationId, String label) {
        List<String> scope = scope(locationId);
        List<MemberHealth> shown = mongoTemplate.find(
                Query.query(Criteria.where("locationId")
                        .in(scope)
                        .orOperator(
                                Criteria.where("label").ne(null),
                                Criteria.where("optedOut").is(true))),
                MemberHealth.class);
        Map<String, Member> members =
                activeMembers(shown.stream().map(MemberHealth::getMemberId).toList());
        List<MemberHealth> live = shown.stream()
                .filter(health -> members.containsKey(health.getMemberId()))
                .toList();
        MemberInsightsCountsDto counts = new MemberInsightsCountsDto(
                count(live, HealthRules.THRIVING),
                count(live, HealthRules.STEADY),
                count(live, HealthRules.DRIFTING),
                (int) live.stream().filter(MemberHealth::isOptedOut).count());
        LocalDate computedOn = live.stream()
                .map(MemberHealth::getComputedOn)
                .filter(Objects::nonNull)
                .max(Comparator.naturalOrder())
                .orElse(null);
        List<MemberHealthRowDto> rows = live.stream()
                .filter(health -> label == null || label.equals(health.getLabel()))
                .map(health -> row(health, members.get(health.getMemberId())))
                .sorted(Comparator.comparing((MemberHealthRowDto row) -> !HealthRules.DRIFTING.equals(row.label()))
                        .thenComparing(MemberHealthRowDto::name, Comparator.nullsLast(String::compareTo)))
                .toList();
        return new MemberInsightsDto(computedOn, scope, counts, rows);
    }

    @Override
    public MemberHealthDto member(String memberId) {
        Member member = mongoTemplate.findById(memberId, Member.class);
        if (member == null || !Member.ACTIVE.equals(member.getState())) {
            throw ApiProblems.notFound();
        }
        locationGuard.requireReach(member.getHomeLocationId());
        if (!insightsOn().contains(member.getHomeLocationId())) {
            throw ApiProblems.notFound();
        }
        MemberHealth health =
                mongoTemplate.findOne(Query.query(Criteria.where("memberId").is(memberId)), MemberHealth.class);
        if (health == null
                || health.getLabel() == null && !health.isOptedOut()
                || LiveMembers.among(mongoTemplate, List.of(memberId)).isEmpty()) {
            throw ApiProblems.notFound();
        }
        if (health.isOptedOut()) {
            return new MemberHealthDto(
                    memberId,
                    member.getName(),
                    health.getLocationId(),
                    null,
                    true,
                    List.of(),
                    health.getComputedOn(),
                    List.of(),
                    null);
        }
        return new MemberHealthDto(
                memberId,
                member.getName(),
                health.getLocationId(),
                health.getLabel(),
                false,
                reasons(health),
                health.getComputedOn(),
                health.getHistory().stream()
                        .map(entry -> new HealthHistoryDto(entry.on(), entry.label()))
                        .toList(),
                HealthRules.DRIFTING.equals(health.getLabel()) ? draft(member) : null);
    }

    @Override
    public MemberInsightsLookBackDto lookBack(String locationId) {
        List<String> scope = scope(locationId);
        ZoneId zone = scope.isEmpty() ? ZoneId.of("Europe/Dublin") : locationGuard.zoneOf(scope.getFirst());
        LocalDate today = LocalDate.now(clock.withZone(zone));
        LocalDate from = today.minusDays(LOOK_BACK_FROM_DAYS);
        LocalDate to = today.minusDays(LOOK_BACK_TO_DAYS);
        List<MemberHealth> kept = mongoTemplate.find(
                Query.query(Criteria.where("locationId")
                        .in(scope)
                        .and("history")
                        .elemMatch(Criteria.where("on").lte(to))),
                MemberHealth.class);
        Map<String, LocalDate> labelledOn = new HashMap<>();
        for (MemberHealth health : kept) {
            driftingDay(health.getHistory(), from, to).ifPresent(on -> labelledOn.put(health.getMemberId(), on));
        }
        List<Membership> cancellations = labelledOn.isEmpty()
                ? List.of()
                : mongoTemplate.find(
                        Query.query(Criteria.where("memberId")
                                .in(labelledOn.keySet())
                                .and("cancelledOn")
                                .gte(from)),
                        Membership.class);
        Set<String> cancelled = cancellations.stream()
                .filter(membership -> {
                    LocalDate on = labelledOn.get(membership.getMemberId());
                    LocalDate cancelledOn = membership.getCancelledOn();
                    return !cancelledOn.isBefore(on) && !cancelledOn.isAfter(on.plusDays(CANCELLED_WITHIN_DAYS));
                })
                .map(Membership::getMemberId)
                .collect(Collectors.toSet());
        return new MemberInsightsLookBackDto(from, to, labelledOn.size(), cancelled.size());
    }

    /**
     * The first day in the window on which the member was labelled drifting: the window's first day when the label in
     * force then was drifting, otherwise the earliest day it changed to drifting inside the window.
     */
    static Optional<LocalDate> driftingDay(List<MemberHealth.HistoryEntry> history, LocalDate from, LocalDate to) {
        String inForce = null;
        for (MemberHealth.HistoryEntry entry : history) {
            if (entry.on().isAfter(from)) {
                break;
            }
            inForce = entry.label();
        }
        if (HealthRules.DRIFTING.equals(inForce)) {
            return Optional.of(from);
        }
        return history.stream()
                .filter(entry -> HealthRules.DRIFTING.equals(entry.label()))
                .map(MemberHealth.HistoryEntry::on)
                .filter(on -> on.isAfter(from) && !on.isAfter(to))
                .min(Comparator.naturalOrder());
    }

    // --- shape ---

    private static MemberHealthRowDto row(MemberHealth health, Member member) {
        return new MemberHealthRowDto(
                health.getMemberId(),
                member.getName(),
                health.getLocationId(),
                health.isOptedOut() ? null : health.getLabel(),
                health.isOptedOut(),
                health.isOptedOut() ? List.of() : reasons(health),
                health.getComputedOn());
    }

    private static List<HealthReasonDto> reasons(MemberHealth health) {
        return health.getReasons().stream()
                .map(reason -> new HealthReasonDto(reason.code(), reason.value(), reason.usual()))
                .toList();
    }

    /**
     * A template until the member insights agent drafts it (slice S13). It names no label or reason: it is written to
     * be sent to the member as it stands.
     */
    private HealthDraftDto draft(Member member) {
        String name = member.getName() == null ? "" : member.getName().trim();
        String first = name.isEmpty() ? "there" : name.split("\\s+")[0];
        OrganisationSettings settings = mongoTemplate.findById(OrganisationIds.SETTINGS, OrganisationSettings.class);
        String signature = settings == null
                        || settings.getName() == null
                        || settings.getName().isBlank()
                ? ""
                : "\n\n" + settings.getName().trim();
        String text = "Hi " + first + ",\n\nWe've missed you on the mats lately. Is everything all right? If anything"
                + " is making it hard to get to class, just reply and let us know. We'd love to see you back soon."
                + signature;
        return new HealthDraftDto(TEMPLATE, text);
    }

    private static int count(List<MemberHealth> records, String label) {
        return (int) records.stream()
                .filter(health -> !health.isOptedOut() && label.equals(health.getLabel()))
                .count();
    }

    private Map<String, Member> activeMembers(List<String> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        // A member who cancelled leaves the list at once, before the next run removes their label.
        Set<String> live = LiveMembers.among(mongoTemplate, ids);
        Query query = Query.query(Criteria.where("_id").in(live).and("state").is(Member.ACTIVE));
        query.fields().include("name", "homeLocationId");
        Set<String> on = insightsOn();
        return mongoTemplate.find(query, Member.class).stream()
                .filter(member -> on.contains(member.getHomeLocationId()))
                .collect(Collectors.toMap(Member::getId, Function.identity()));
    }

    // --- scope ---

    /** Open locations where Member insights applies (it follows Attendance at each location). */
    private Set<String> insightsOn() {
        return InsightsLocations.of(featureFlags);
    }

    private List<String> scope(String locationId) {
        Set<String> open = insightsOn();
        if (locationId != null) {
            if (!open.contains(locationId)) {
                throw ApiProblems.notFound();
            }
            locationGuard.requireReach(locationId);
            return List.of(locationId);
        }
        Optional<Set<String>> reachable = locationGuard.reachable();
        return open.stream()
                .filter(id -> reachable.isEmpty() || reachable.get().contains(id))
                .sorted()
                .toList();
    }
}
