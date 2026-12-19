package com.bjjeire.api.memberhealth;

import com.bjjeire.api.attendance.Attendance;
import com.bjjeire.api.belt.MemberRank;
import com.bjjeire.api.belt.Promotion;
import com.bjjeire.api.billing.Payment;
import com.bjjeire.api.booking.Booking;
import com.bjjeire.api.member.Member;
import com.bjjeire.api.member.Payer;
import com.bjjeire.api.membership.Membership;
import com.bjjeire.api.organisation.LocationGuard;
import com.bjjeire.api.web.FeatureFlagService;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.bson.types.ObjectId;
import org.springframework.context.annotation.Profile;
import org.springframework.data.mongodb.core.BulkOperations;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Works out every adult member's health label nightly, at each location where Member insights is on (spec 010 slice
 * S12). One copy runs at a time (spec 008). Safe to repeat: the history gains an entry only when a label changes. A
 * child's record is removed; an opted-out member's keeps only that they opted out; a member no longer active keeps
 * their history, for the look-back, and loses their label.
 */
@Component
@Profile("!seeder")
public class MemberHealthSweep {
    static final int HISTORY_DAYS = 26 * 7;
    private static final int RECENT_DAYS = 28;
    private static final int PROMOTION_YEARS = 3;
    private static final int MIN_PROMOTION_GAPS = 5;
    private static final ZoneId FALLBACK_ZONE = ZoneId.of("Europe/Dublin");

    private final MongoTemplate mongoTemplate;
    private final FeatureFlagService featureFlags;
    private final LocationGuard locationGuard;
    private final Clock clock;

    /** Wires the collaborators. */
    public MemberHealthSweep(
            MongoTemplate mongoTemplate, FeatureFlagService featureFlags, LocationGuard locationGuard, Clock clock) {
        this.mongoTemplate = mongoTemplate;
        this.featureFlags = featureFlags;
        this.locationGuard = locationGuard;
        this.clock = clock;
    }

    /** Nightly, after the metric rollups. */
    @Scheduled(cron = "${bjj-platform.member-health.sweep-cron:0 0 4 * * *}", zone = "UTC")
    @SchedulerLock(name = "memberHealthSweep", lockAtMostFor = "PT1H")
    public void sweep() {
        Map<String, Map<String, Boolean>> flags = featureFlags.locations();
        List<String> on = List.copyOf(InsightsLocations.of(featureFlags));
        Map<String, ZoneId> zones = locationGuard.zones();
        if (on.isEmpty()) {
            // Off everywhere: still end every label, so the look-back never reads one as lasting through the gap.
            BulkOperations bulk = mongoTemplate.bulkOps(BulkOperations.BulkMode.UNORDERED, MemberHealth.class);
            List<MemberHealth> labelled = mongoTemplate.find(
                    Query.query(new Criteria()
                            .orOperator(
                                    Criteria.where("label").exists(true),
                                    Criteria.where("optedOut").is(true))),
                    MemberHealth.class);
            if (unlabelLeavers(bulk, labelled, Set.of(), zones)) {
                bulk.execute();
            }
            return;
        }
        Map<String, LocalDate> todays = new HashMap<>();
        for (String locationId : on) {
            todays.put(locationId, LocalDate.now(clock.withZone(zones.getOrDefault(locationId, FALLBACK_ZONE))));
        }
        List<Member> active = mongoTemplate.find(
                Query.query(Criteria.where("homeLocationId").in(on).and("state").is(Member.ACTIVE)), Member.class);
        // A child is left out first, from the member and their payer alone: none of their memberships, check-ins,
        // bookings, payments or ranks is read below.
        Map<String, Payer> payers = payers(active);
        Map<Boolean, List<Member>> byChild = active.stream()
                .collect(Collectors.partitioningBy(
                        member -> person(member, payers).child(todays.get(member.getHomeLocationId()))));
        List<Member> children = byChild.get(true);
        Set<String> live = LiveMembers.among(
                mongoTemplate, byChild.get(false).stream().map(Member::getId).toList());
        List<Member> adults = byChild.get(false).stream()
                .filter(member -> live.contains(member.getId()))
                .toList();
        Set<String> memberIds = new HashSet<>();
        children.forEach(child -> memberIds.add(child.getId()));
        adults.forEach(adult -> memberIds.add(adult.getId()));
        // A member who moved here from another location keeps the history kept there.
        Map<String, MemberHealth> kept = mongoTemplate
                .find(
                        // Every labelled record too, so a location where the feature went off is unlabelled.
                        Query.query(new Criteria()
                                .orOperator(
                                        Criteria.where("locationId").in(on),
                                        Criteria.where("memberId").in(memberIds),
                                        Criteria.where("label").exists(true),
                                        Criteria.where("optedOut").is(true))),
                        MemberHealth.class)
                .stream()
                .collect(Collectors.toMap(MemberHealth::getMemberId, Function.identity(), (a, b) -> a));

        BulkOperations bulk = mongoTemplate.bulkOps(BulkOperations.BulkMode.UNORDERED, MemberHealth.class);
        boolean writes = false;
        for (Member child : children) {
            bulk.remove(Query.query(Criteria.where("memberId").is(child.getId())));
            writes = true;
        }
        Inputs inputs = inputs(
                new ArrayList<>(flags.keySet()),
                adults.stream().map(Member::getId).collect(Collectors.toSet()),
                todays);
        for (Member member : adults) {
            LocalDate today = todays.get(member.getHomeLocationId());
            HealthRules.Assessment assessment =
                    HealthRules.assess(person(member, payers), inputs.signals(member, today), today);
            bulk.upsert(
                    Query.query(Criteria.where("memberId").is(member.getId())),
                    update(member, assessment, kept.get(member.getId()), today));
            writes = true;
        }
        writes |= unlabelLeavers(bulk, kept.values(), memberIds, zones);
        if (writes) {
            bulk.execute();
        }
    }

    /**
     * A member who no longer holds a live membership, is no longer active, or moved to a location where Member insights
     * is off, loses their label and keeps their history, which gains an {@code unlabelled} entry.
     */
    private boolean unlabelLeavers(
            BulkOperations bulk, Collection<MemberHealth> kept, Set<String> memberIds, Map<String, ZoneId> zones) {
        boolean writes = false;
        for (MemberHealth health : kept) {
            boolean labelled = health.getLabel() != null || health.isOptedOut();
            if (memberIds.contains(health.getMemberId()) || !labelled) {
                continue;
            }
            // The day where the member's record was kept.
            LocalDate today = LocalDate.now(clock.withZone(zones.getOrDefault(health.getLocationId(), FALLBACK_ZONE)));
            Update update = new Update()
                    .unset("label")
                    .set("optedOut", false)
                    .set("reasons", List.of())
                    .set("computedOn", today);
            if (health.getLabel() != null) {
                update.set("history", history(health, HealthRules.UNLABELLED, today));
            }
            bulk.updateOne(Query.query(Criteria.where("_id").is(health.getId())), update);
            writes = true;
        }
        return writes;
    }

    private Map<String, Payer> payers(List<Member> members) {
        Set<String> payerIds = members.stream()
                .map(Member::getPayerId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (payerIds.isEmpty()) {
            return Map.of();
        }
        return mongoTemplate.find(Query.query(Criteria.where("_id").in(payerIds)), Payer.class).stream()
                .collect(Collectors.toMap(Payer::getId, Function.identity()));
    }

    private static HealthRules.Person person(Member member, Map<String, Payer> payers) {
        Payer payer = member.getPayerId() == null ? null : payers.get(member.getPayerId());
        LocalDate dateOfBirth =
                member.getDateOfBirth() == null || member.getDateOfBirth().isBlank()
                        ? null
                        : LocalDate.parse(member.getDateOfBirth());
        // A payer that is not the member, or cannot be found, answers for someone else.
        boolean paidForByOther =
                member.getPayerId() != null && (payer == null || !member.getId().equals(payer.getMemberId()));
        return new HealthRules.Person(
                dateOfBirth,
                member.getGuardianIds() != null && !member.getGuardianIds().isEmpty(),
                paidForByOther,
                member.isInsightsOptOut());
    }

    private static Update update(
            Member member, HealthRules.Assessment assessment, MemberHealth before, LocalDate today) {
        List<MemberHealth.HistoryEntry> history =
                assessment.optedOut() ? List.of() : history(before, assessment.label(), today);
        Update update = new Update()
                .setOnInsert("_id", new ObjectId().toHexString())
                .set("locationId", member.getHomeLocationId())
                .set("optedOut", assessment.optedOut())
                .set("reasons", assessment.reasons())
                .set("computedOn", today)
                .set("history", history);
        if (assessment.label() == null) {
            update.unset("label");
        } else {
            update.set("label", assessment.label());
        }
        return update;
    }

    /** Adds today's label when it changed, and drops entries older than 26 weeks except the one in force then. */
    static List<MemberHealth.HistoryEntry> history(MemberHealth before, String label, LocalDate today) {
        List<MemberHealth.HistoryEntry> history =
                new ArrayList<>(before == null || before.getHistory() == null ? List.of() : before.getHistory());
        if (history.isEmpty() || !history.getLast().label().equals(label)) {
            history.add(new MemberHealth.HistoryEntry(today, label));
        }
        LocalDate cutoff = today.minusDays(HISTORY_DAYS);
        while (history.size() > 1 && history.get(1).on().isBefore(cutoff)) {
            history.removeFirst();
        }
        return history;
    }

    // --- inputs ---

    private Inputs inputs(Collection<String> locations, Set<String> memberIds, Map<String, LocalDate> todays) {
        LocalDate earliest =
                todays.values().stream().min(Comparator.naturalOrder()).orElseThrow();
        Instant now = clock.instant();
        Instant recent = now.minus(Duration.ofDays(RECENT_DAYS));
        return new Inputs(
                checkIns(locations, memberIds, earliest.minusDays(7L * HealthRules.USUAL_WEEKS)),
                countBy(
                        Booking.class,
                        Criteria.where("state")
                                .in(Booking.NO_SHOW, Booking.LATE_CANCELLED)
                                .and("startsAt")
                                .gte(recent)
                                .lt(now),
                        memberIds),
                failedPayments(recent, memberIds),
                frozen(memberIds),
                ranks(memberIds),
                usualWeeksBetweenPromotions(earliest));
    }

    /** Each member's check-ins by local day, over the usual's weeks, at every location. */
    private Map<String, Map<LocalDate, Integer>> checkIns(
            Collection<String> locations, Set<String> memberIds, LocalDate from) {
        if (memberIds.isEmpty()) {
            return Map.of();
        }
        Query query = Query.query(Criteria.where("locationId")
                .in(locations)
                .and("memberId")
                .in(memberIds)
                .and("sessionDate")
                .gte(from));
        query.fields().include("memberId", "sessionDate");
        Map<String, Map<LocalDate, Integer>> byMember = new HashMap<>();
        for (Attendance attendance : mongoTemplate.find(query, Attendance.class)) {
            if (attendance.getMemberId() != null && attendance.getSessionDate() != null) {
                byMember.computeIfAbsent(attendance.getMemberId(), id -> new HashMap<>())
                        .merge(attendance.getSessionDate(), 1, Integer::sum);
            }
        }
        return byMember;
    }

    private Map<String, Integer> failedPayments(Instant since, Set<String> memberIds) {
        Map<String, Integer> failed = countBy(
                Payment.class,
                Criteria.where("status").is(Payment.FAILED).and("at").gte(since),
                memberIds);
        countBy(Membership.class, Criteria.where("state").is(Membership.PAST_DUE), memberIds)
                .forEach((memberId, count) -> failed.merge(memberId, count, Integer::sum));
        return failed;
    }

    private Set<String> frozen(Set<String> memberIds) {
        return countBy(Membership.class, Criteria.where("state").is(Membership.FROZEN), memberIds)
                .keySet();
    }

    /** Rows of {@code type} matching {@code criteria}, counted by member, read only for {@code memberIds}. */
    private Map<String, Integer> countBy(Class<?> type, Criteria criteria, Set<String> memberIds) {
        if (memberIds.isEmpty()) {
            return new HashMap<>();
        }
        Query query = Query.query(criteria.and("memberId").in(memberIds));
        query.fields().include("memberId");
        Map<String, Integer> counts = new HashMap<>();
        for (org.bson.Document row :
                mongoTemplate.find(query, org.bson.Document.class, mongoTemplate.getCollectionName(type))) {
            counts.merge(row.getString("memberId"), 1, Integer::sum);
        }
        return counts;
    }

    private Map<String, List<MemberRank>> ranks(Set<String> memberIds) {
        if (memberIds.isEmpty()) {
            return Map.of();
        }
        return mongoTemplate.find(Query.query(Criteria.where("memberId").in(memberIds)), MemberRank.class).stream()
                .collect(Collectors.groupingBy(MemberRank::getMemberId));
    }

    /** The median weeks between a member's promotions over the last three years; null with too few to tell. */
    private Integer usualWeeksBetweenPromotions(LocalDate today) {
        Query query = Query.query(Criteria.where("on").gte(today.minusYears(PROMOTION_YEARS)));
        query.fields().include("memberId", "beltSystemId", "on");
        Map<String, List<LocalDate>> byMember = new HashMap<>();
        for (Promotion promotion : mongoTemplate.find(query, Promotion.class)) {
            byMember.computeIfAbsent(
                            promotion.getMemberId() + "|" + promotion.getBeltSystemId(), key -> new ArrayList<>())
                    .add(promotion.getOn());
        }
        List<Long> gaps = new ArrayList<>();
        for (List<LocalDate> days : byMember.values()) {
            days.sort(Comparator.naturalOrder());
            for (int index = 1; index < days.size(); index++) {
                gaps.add(ChronoUnit.WEEKS.between(days.get(index - 1), days.get(index)));
            }
        }
        if (gaps.size() < MIN_PROMOTION_GAPS) {
            return null;
        }
        gaps.sort(Comparator.naturalOrder());
        int middle = gaps.size() / 2;
        long median = gaps.size() % 2 == 1 ? gaps.get(middle) : (gaps.get(middle - 1) + gaps.get(middle)) / 2;
        return (int) median;
    }

    /**
     * What one run reads, for every member at once.
     *
     * @param checkIns by member, check-ins by local day
     * @param missedBookings by member, no-shows and late cancellations in 28 days
     * @param failedPayments by member, failed payments in 28 days plus memberships past due
     * @param frozen members with a frozen membership
     * @param ranks by member, ranks held
     * @param usualWeeksBetweenPromotions the organisation's median, or null
     */
    private record Inputs(
            Map<String, Map<LocalDate, Integer>> checkIns,
            Map<String, Integer> missedBookings,
            Map<String, Integer> failedPayments,
            Set<String> frozen,
            Map<String, List<MemberRank>> ranks,
            Integer usualWeeksBetweenPromotions) {
        HealthRules.Signals signals(Member member, LocalDate today) {
            String id = member.getId();
            int[] weeks = new int[HealthRules.USUAL_WEEKS];
            checkIns.getOrDefault(id, Map.of()).forEach((day, count) -> {
                long back = ChronoUnit.DAYS.between(day, today);
                if (back >= 0 && back < 7L * HealthRules.USUAL_WEEKS) {
                    weeks[(int) (back / 7)] += count;
                }
            });
            LocalDate joined = member.getCreatedAt() == null
                    ? today
                    : LocalDate.ofInstant(member.getCreatedAt(), ZoneId.of("UTC"));
            int tenureWeeks = (int) Math.max(0, ChronoUnit.WEEKS.between(joined, today));
            List<MemberRank> held = ranks.getOrDefault(id, List.of());
            Integer weeksSincePromotion = held.stream()
                    .map(MemberRank::getSince)
                    .filter(java.util.Objects::nonNull)
                    .max(Comparator.naturalOrder())
                    .map(since -> (int) ChronoUnit.WEEKS.between(since, today))
                    .orElse(null);
            boolean ready = held.stream()
                    .anyMatch(rank ->
                            rank.getReadiness() != null && rank.getReadiness().isReady());
            return new HealthRules.Signals(
                    weeks,
                    Math.min(HealthRules.USUAL_WEEKS, tenureWeeks),
                    missedBookings.getOrDefault(id, 0),
                    failedPayments.getOrDefault(id, 0),
                    frozen.contains(id),
                    weeksSincePromotion,
                    usualWeeksBetweenPromotions,
                    ready,
                    tenureWeeks);
        }
    }
}
