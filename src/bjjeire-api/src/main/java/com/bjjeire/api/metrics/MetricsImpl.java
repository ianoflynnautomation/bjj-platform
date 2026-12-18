package com.bjjeire.api.metrics;

import com.bjjeire.api.organisation.LocationGuard;
import com.bjjeire.api.web.FeatureFlagService;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.bson.Document;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

/** The catalogue over the organisation's own database. */
@Service
@Profile("!seeder")
public class MetricsImpl implements Metrics {
    private static final ZoneId FALLBACK_ZONE = ZoneId.of("Europe/Dublin");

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
        List<MetricWindow.Slice> slices = new ArrayList<>();
        byZone.forEach(
                (zone, ids) -> slices.add(new MetricWindow.Slice(zone, LocalDate.now(clock.withZone(zone)), ids)));
        return MetricWindow.of(slices);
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
        long value = count(metric, MetricWindow.of(List.of(new MetricWindow.Slice(zone, day, List.of(locationId)))));
        Query key = Query.query(Criteria.where("locationId")
                .is(locationId)
                .and("day")
                .is(day)
                .and("metric")
                .is(metric.key())
                .and("dimensions")
                .is(Map.of()));
        Update update = new Update()
                .set("value", value)
                .set("version", metric.version())
                .set("updatedAt", clock.instant());
        try {
            mongoTemplate.upsert(key, update, MetricRollup.class);
        } catch (DuplicateKeyException raced) {
            // Two writers inserted the same key at once. The row exists now; recounting set the same value.
            mongoTemplate.updateFirst(key, update, MetricRollup.class);
        }
    }
}
