package com.bjjeire.api.metrics;

import com.bjjeire.api.attendance.Attendance;
import com.bjjeire.api.billing.Invoice;
import com.bjjeire.api.billing.InvoiceLine;
import com.bjjeire.api.billing.Payment;
import com.bjjeire.api.membership.Membership;
import com.bjjeire.api.membership.MembershipPlan;
import com.bjjeire.api.organisation.LocationGuard;
import com.bjjeire.api.web.FeatureFlagService;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.bson.Document;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.DateOperators;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

/** The catalogue over the organisation's own database. */
@Service
@Profile("!seeder")
public class MetricsImpl implements Metrics {
    private static final ZoneId FALLBACK_ZONE = ZoneId.of("Europe/Dublin");
    private static final int COMPACT_AFTER_DAYS = 90;
    private static final List<Metric> COMPACTED = List.of(Metric.CHECK_INS, Metric.CHECK_INS_BY_HOUR);

    private final MongoTemplate mongoTemplate;
    private final FeatureFlagService featureFlags;
    private final LocationGuard locationGuard;
    private final Clock clock;

    /** Wires the collaborators. */
    public MetricsImpl(
            MongoTemplate mongoTemplate, FeatureFlagService featureFlags, LocationGuard locationGuard, Clock clock) {
        this.mongoTemplate = mongoTemplate;
        this.featureFlags = featureFlags;
        this.locationGuard = locationGuard;
        this.clock = clock;
    }

    @Override
    public MetricWindow today(Metric metric, Collection<String> locationIds) {
        List<MetricWindow.Slice> slices = new ArrayList<>();
        byZone(metric, locationIds)
                .forEach((zone, ids) ->
                        slices.add(new MetricWindow.Slice(zone, LocalDate.now(clock.withZone(zone)), ids)));
        return MetricWindow.of(slices);
    }

    @Override
    public MetricPeriod period(Metric metric, Collection<String> locationIds, LocalDate from, LocalDate to) {
        List<MetricPeriod.Slice> slices = new ArrayList<>();
        byZone(metric, locationIds).forEach((zone, ids) -> slices.add(new MetricPeriod.Slice(zone, from, to, ids)));
        return new MetricPeriod(slices);
    }

    /** The locations where the metric's feature is on, grouped by zone. */
    private Map<ZoneId, List<String>> byZone(Metric metric, Collection<String> locationIds) {
        Map<String, Map<String, Boolean>> flags = featureFlags.locations();
        Map<String, ZoneId> zones = locationGuard.zones();
        Map<ZoneId, List<String>> byZone = new LinkedHashMap<>();
        for (String locationId : locationIds) {
            Map<String, Boolean> at = flags.get(locationId);
            if (at != null && Boolean.TRUE.equals(at.get(metric.flag().wireName()))) {
                byZone.computeIfAbsent(zones.getOrDefault(locationId, FALLBACK_ZONE), zone -> new ArrayList<>())
                        .add(locationId);
            }
        }
        return byZone;
    }

    @Override
    public long count(Metric metric, MetricWindow window) {
        if (window.isEmpty()) {
            return 0;
        }
        return mongoTemplate.count(MetricDefinitions.query(metric, window), MetricDefinitions.source(metric));
    }

    @Override
    public List<?> records(Metric metric, MetricWindow window) {
        if (window.isEmpty()) {
            return List.of();
        }
        return mongoTemplate.find(MetricDefinitions.query(metric, window), MetricDefinitions.source(metric));
    }

    @Override
    public long count(Metric metric, MetricPeriod period) {
        if (period.isEmpty()) {
            return 0;
        }
        return mongoTemplate.count(MetricDefinitions.query(metric, period), MetricDefinitions.source(metric));
    }

    @Override
    public List<?> records(Metric metric, MetricPeriod period) {
        if (period.isEmpty()) {
            return List.of();
        }
        return mongoTemplate.find(MetricDefinitions.query(metric, period), MetricDefinitions.source(metric));
    }

    @Override
    public Map<String, Long> amountByCurrency(Metric metric, MetricWindow window) {
        Map<String, Long> totals = new TreeMap<>();
        if (window.isEmpty()) {
            return totals;
        }
        Aggregation sum = Aggregation.newAggregation(
                Aggregation.match(MetricDefinitions.criteria(metric, window)),
                Aggregation.group("currency").sum("amount").as("total"));
        for (Document row : mongoTemplate
                .aggregate(sum, MetricDefinitions.source(metric), Document.class)
                .getMappedResults()) {
            totals.put(row.getString("_id"), ((Number) row.get("total")).longValue());
        }
        return totals;
    }

    // --- revenue (slice S10) ---

    @Override
    public List<RevenuePart> revenueParts(MetricPeriod period) {
        List<Payment> payments = cast(records(Metric.REVENUE, period), Payment.class);
        if (payments.isEmpty()) {
            return List.of();
        }
        Map<String, Invoice> invoices = byId(
                payments.stream()
                        .map(Payment::getInvoiceId)
                        .filter(Objects::nonNull)
                        .collect(Collectors.toSet()),
                Invoice.class,
                Invoice::getId);
        Set<String> membershipIds = new HashSet<>();
        payments.stream().map(Payment::getMembershipId).filter(Objects::nonNull).forEach(membershipIds::add);
        invoices.values().stream()
                .flatMap(invoice -> invoice.getLines().stream())
                .filter(line -> InvoiceLine.MEMBERSHIP.equals(line.kind()) && line.refId() != null)
                .forEach(line -> membershipIds.add(line.refId()));
        Map<String, Membership> memberships = byId(membershipIds, Membership.class, Membership::getId);
        Map<String, MembershipPlan> plans = byId(
                memberships.values().stream()
                        .map(Membership::getPlanId)
                        .filter(Objects::nonNull)
                        .collect(Collectors.toSet()),
                MembershipPlan.class,
                MembershipPlan::getId);

        List<RevenuePart> parts = new ArrayList<>();
        for (Payment payment : payments) {
            Invoice invoice = payment.getInvoiceId() == null ? null : invoices.get(payment.getInvoiceId());
            if (invoice == null || invoice.getLines().isEmpty()) {
                // A payment may name neither an invoice nor a membership; the immutable map refuses a null key.
                String planId = payment.getMembershipId() == null
                        ? RevenuePart.NO_PLAN
                        : planOf(memberships.get(payment.getMembershipId()));
                parts.add(part(payment, payment.getAmount(), planId, plans, InvoiceLine.MEMBERSHIP));
                continue;
            }
            List<InvoiceLine> lines = invoice.getLines();
            List<Integer> shares = MetricMaths.split(
                    payment.getAmount(), lines.stream().map(InvoiceLine::amount).toList());
            for (int i = 0; i < lines.size(); i++) {
                InvoiceLine line = lines.get(i);
                boolean membership = InvoiceLine.MEMBERSHIP.equals(line.kind());
                String planId = membership ? planOf(memberships.get(line.refId())) : RevenuePart.NO_PLAN;
                String item = InvoiceLine.SALE.equals(line.kind()) ? MetricMaths.item(line.description()) : line.kind();
                parts.add(part(payment, shares.get(i), planId, plans, item));
            }
        }
        return parts;
    }

    private static String planOf(Membership membership) {
        return membership == null || membership.getPlanId() == null ? RevenuePart.NO_PLAN : membership.getPlanId();
    }

    private static RevenuePart part(
            Payment payment, long amount, String planId, Map<String, MembershipPlan> plans, String item) {
        MembershipPlan plan = plans.get(planId);
        return new RevenuePart(
                payment.getId(),
                payment.getMemberId(),
                payment.getLocationId(),
                payment.getMethod(),
                payment.getCurrency(),
                payment.getAt(),
                amount,
                plan == null ? RevenuePart.NO_PLAN : planId,
                plan == null ? null : plan.getName(),
                item);
    }

    private <T> Map<String, T> byId(Set<String> ids, Class<T> type, Function<T, String> id) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return mongoTemplate.find(Query.query(Criteria.where("_id").in(ids)), type).stream()
                .collect(Collectors.toMap(id, record -> record));
    }

    // --- rollups ---

    @Override
    public Map<LocalDate, Long> dailyTotals(
            Metric metric, Collection<String> locationIds, LocalDate from, LocalDate to) {
        Map<LocalDate, Long> totals = new TreeMap<>();
        for (LocalDate day = from; !day.isAfter(to); day = day.plusDays(1)) {
            totals.put(day, 0L);
        }
        if (locationIds.isEmpty()) {
            return totals;
        }
        Query rollups = Query.query(Criteria.where("metric")
                .is(metric.key())
                .and("locationId")
                .in(locationIds)
                .and("grain")
                .is(null)
                .and("day")
                .gte(from)
                .lte(to)
                .and("dimensions")
                .is(Map.of()));
        for (MetricRollup rollup : mongoTemplate.find(rollups, MetricRollup.class)) {
            totals.merge(rollup.getDay(), rollup.getValue(), Long::sum);
        }
        return totals;
    }

    @Override
    public void refresh(Metric metric, String locationId, LocalDate day) {
        ZoneId zone = locationGuard.zones().getOrDefault(locationId, FALLBACK_ZONE);
        if (COMPACTED.contains(metric) && compacted(metric, locationId, YearMonth.from(day))) {
            // The day is already folded into its month: recount the month, so the day is never counted twice.
            YearMonth month = YearMonth.from(day);
            store(
                    metric,
                    locationId,
                    MetricRollup.MONTH,
                    month.atDay(1),
                    recountMonth(metric, locationId, month, zone));
            return;
        }
        if (metric == Metric.CHECK_INS_BY_HOUR) {
            Map<Map<String, String>, Long> cells = new HashMap<>();
            hoursOn(locationId, day, zone)
                    .forEach((hour, value) ->
                            cells.put(hourKey(hour, day.getDayOfWeek().getValue()), value));
            store(metric, locationId, null, day, cells);
            return;
        }
        long value = count(metric, MetricWindow.of(List.of(new MetricWindow.Slice(zone, day, List.of(locationId)))));
        store(metric, locationId, null, day, Map.of(Map.of(), value));
    }

    @Override
    public List<HourCell> hourCells(String locationId, LocalDate from, LocalDate to) {
        Criteria daily = Criteria.where("grain").is(null).and("day").gte(from).lte(to);
        Criteria monthly = Criteria.where("grain")
                .is(MetricRollup.MONTH)
                .and("day")
                .gte(from.withDayOfMonth(1))
                .lte(to);
        Query query = Query.query(Criteria.where("locationId")
                .is(locationId)
                .and("metric")
                .is(Metric.CHECK_INS_BY_HOUR.key())
                .orOperator(daily, monthly));
        Map<String, Long> totals = new TreeMap<>();
        for (MetricRollup rollup : mongoTemplate.find(query, MetricRollup.class)) {
            String key = YearMonth.from(rollup.getDay()) + "|"
                    + rollup.getDimensions().get(MetricRollup.WEEKDAY) + "|"
                    + rollup.getDimensions().get(MetricRollup.HOUR);
            totals.merge(key, rollup.getValue(), Long::sum);
        }
        List<HourCell> cells = new ArrayList<>();
        totals.forEach((key, value) -> {
            String[] parts = key.split("\\|");
            if (value > 0) {
                cells.add(new HourCell(
                        YearMonth.parse(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2]), value));
            }
        });
        return cells;
    }

    @Override
    public void compact(String locationId, LocalDate today) {
        LocalDate before = today.minusDays(COMPACT_AFTER_DAYS).withDayOfMonth(1);
        Query old = Query.query(Criteria.where("locationId")
                .is(locationId)
                .and("grain")
                .is(null)
                .and("metric")
                .in(COMPACTED.stream().map(Metric::key).toList())
                .and("day")
                .lt(before));
        old.fields().include("day");
        Set<YearMonth> months = new TreeSet<>();
        for (MetricRollup rollup : mongoTemplate.find(old, MetricRollup.class)) {
            months.add(YearMonth.from(rollup.getDay()));
        }
        ZoneId zone = locationGuard.zones().getOrDefault(locationId, FALLBACK_ZONE);
        for (YearMonth month : months) {
            for (Metric metric : COMPACTED) {
                store(
                        metric,
                        locationId,
                        MetricRollup.MONTH,
                        month.atDay(1),
                        recountMonth(metric, locationId, month, zone));
                mongoTemplate.remove(
                        Query.query(Criteria.where("locationId")
                                .is(locationId)
                                .and("grain")
                                .is(null)
                                .and("metric")
                                .is(metric.key())
                                .and("day")
                                .gte(month.atDay(1))
                                .lte(month.atEndOfMonth())),
                        MetricRollup.class);
            }
        }
    }

    @Override
    public void backfillHours(String locationId) {
        Query earliest = Query.query(Criteria.where("locationId")
                        .is(locationId)
                        .and("metric")
                        .is(Metric.CHECK_INS_BY_HOUR.key()))
                .with(Sort.by(Sort.Direction.ASC, "day"))
                .limit(1);
        MetricRollup first = mongoTemplate.findOne(earliest, MetricRollup.class);
        Criteria before = Criteria.where("locationId").is(locationId);
        if (first != null) {
            before = before.and("sessionDate").lt(first.getDay());
        }
        // Each day with check-ins and no rollup yet: history recorded before the hour rollups existed (slice S10).
        // Compaction then folds the old months; a second run finds nothing before the earliest rollup.
        for (LocalDate day :
                mongoTemplate.findDistinct(Query.query(before), "sessionDate", Attendance.class, LocalDate.class)) {
            refresh(Metric.CHECK_INS_BY_HOUR, locationId, day);
        }
    }

    private boolean compacted(Metric metric, String locationId, YearMonth month) {
        return mongoTemplate.exists(
                Query.query(Criteria.where("locationId")
                        .is(locationId)
                        .and("grain")
                        .is(MetricRollup.MONTH)
                        .and("metric")
                        .is(metric.key())
                        .and("day")
                        .is(month.atDay(1))),
                MetricRollup.class);
    }

    /** The month's values from the records, by dimensions: the same rule the daily recount uses, over every day. */
    private Map<Map<String, String>, Long> recountMonth(
            Metric metric, String locationId, YearMonth month, ZoneId zone) {
        Map<Map<String, String>, Long> cells = new HashMap<>();
        for (LocalDate day = month.atDay(1); !day.isAfter(month.atEndOfMonth()); day = day.plusDays(1)) {
            if (metric == Metric.CHECK_INS_BY_HOUR) {
                int weekday = day.getDayOfWeek().getValue();
                hoursOn(locationId, day, zone)
                        .forEach((hour, value) -> cells.merge(hourKey(hour, weekday), value, Long::sum));
            }
        }
        if (metric != Metric.CHECK_INS_BY_HOUR) {
            MetricPeriod period = new MetricPeriod(
                    List.of(new MetricPeriod.Slice(zone, month.atDay(1), month.atEndOfMonth(), List.of(locationId))));
            cells.put(Map.of(), count(metric, period));
        }
        return cells;
    }

    /** Check-ins on one session day at the location, by the local hour they were recorded. */
    private Map<Integer, Long> hoursOn(String locationId, LocalDate day, ZoneId zone) {
        Aggregation byHour = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("locationId")
                        .is(locationId)
                        .and("sessionDate")
                        .is(day)),
                Aggregation.project()
                        .and(DateOperators.Hour.hourOf("at").withTimezone(DateOperators.Timezone.valueOf(zone.getId())))
                        .as("hour"),
                Aggregation.group("hour").count().as("value"));
        Map<Integer, Long> hours = new TreeMap<>();
        for (Document row : mongoTemplate
                .aggregate(byHour, Attendance.class, Document.class)
                .getMappedResults()) {
            if (row.get("_id") instanceof Number hour) {
                hours.put(hour.intValue(), ((Number) row.get("value")).longValue());
            }
        }
        return hours;
    }

    private static Map<String, String> hourKey(int hour, int weekday) {
        Map<String, String> key = new LinkedHashMap<>();
        key.put(MetricRollup.HOUR, Integer.toString(hour));
        key.put(MetricRollup.WEEKDAY, Integer.toString(weekday));
        return key;
    }

    /**
     * Sets each value at its dimensions and deletes the key's other dimensions, so a cell that no longer has a record
     * is gone. Recounted, never added to, so a second run leaves the same rows.
     */
    private void store(
            Metric metric, String locationId, String grain, LocalDate day, Map<Map<String, String>, Long> values) {
        for (Map.Entry<Map<String, String>, Long> value : values.entrySet()) {
            Query key = Query.query(Criteria.where("locationId")
                    .is(locationId)
                    .and("grain")
                    .is(grain)
                    .and("day")
                    .is(day)
                    .and("metric")
                    .is(metric.key())
                    .and("dimensions")
                    .is(value.getKey()));
            Update update = new Update()
                    .set("value", value.getValue())
                    .set("version", metric.version())
                    .set("updatedAt", clock.instant());
            if (grain != null) {
                update.set("grain", grain);
            }
            try {
                mongoTemplate.upsert(key, update, MetricRollup.class);
            } catch (DuplicateKeyException raced) {
                // Two writers inserted the same key at once. The row exists now; recounting set the same value.
                mongoTemplate.updateFirst(key, update, MetricRollup.class);
            }
        }
        if (metric == Metric.CHECK_INS_BY_HOUR) {
            Criteria stale = Criteria.where("locationId")
                    .is(locationId)
                    .and("grain")
                    .is(grain)
                    .and("day")
                    .is(day)
                    .and("metric")
                    .is(metric.key())
                    .and("dimensions")
                    .nin(new ArrayList<>(values.keySet()));
            mongoTemplate.remove(Query.query(stale), MetricRollup.class);
        }
    }

    private static <T> List<T> cast(List<?> records, Class<T> type) {
        return records.stream().map(type::cast).toList();
    }
}
