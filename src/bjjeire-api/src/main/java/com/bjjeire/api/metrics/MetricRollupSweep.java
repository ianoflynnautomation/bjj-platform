package com.bjjeire.api.metrics;

import com.bjjeire.api.organisation.LocationGuard;
import com.bjjeire.api.web.FeatureFlag;
import com.bjjeire.api.web.FeatureFlagService;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Rebuilds the last three days of daily rollups from the records, so a missed or failed listener heals itself by the
 * next morning, then compacts full months older than 90 days into monthly rollups (ADR-0034, slice S10). One copy runs
 * at a time (spec 008).
 */
@Component
@Profile("!seeder")
public class MetricRollupSweep {
    static final int DAYS = 3;
    private static final List<Metric> DAILY = List.of(Metric.CHECK_INS, Metric.CHECK_INS_BY_HOUR);

    private final Metrics metrics;
    private final FeatureFlagService featureFlags;
    private final LocationGuard locationGuard;
    private final Clock clock;

    /** Wires the collaborators. */
    public MetricRollupSweep(
            Metrics metrics, FeatureFlagService featureFlags, LocationGuard locationGuard, Clock clock) {
        this.metrics = metrics;
        this.featureFlags = featureFlags;
        this.locationGuard = locationGuard;
        this.clock = clock;
    }

    /**
     * Nightly. Recounts today and the two days before it, at every open location where the metric's feature is on;
     * then, at every open location, builds hour rollups for check-ins older than any (history from before slice S10)
     * and compacts old months.
     */
    @Scheduled(cron = "${bjj-platform.metrics.rollup-sweep-cron:0 30 3 * * *}", zone = "UTC")
    // The first night after slice S10 also builds the hour history, so the lock allows for a long run.
    @SchedulerLock(name = "metricRollupSweep", lockAtMostFor = "PT2H")
    public void sweep() {
        Map<String, Map<String, Boolean>> locations = featureFlags.locations();
        Map<String, ZoneId> zones = locationGuard.zones();
        for (Metric metric : DAILY) {
            for (Map.Entry<String, Map<String, Boolean>> location : locations.entrySet()) {
                if (!on(location.getValue(), metric.flag())) {
                    continue;
                }
                ZoneId zone = zones.getOrDefault(location.getKey(), ZoneId.of("Europe/Dublin"));
                LocalDate today = LocalDate.now(clock.withZone(zone));
                for (int back = 0; back < DAYS; back++) {
                    metrics.refresh(metric, location.getKey(), today.minusDays(back));
                }
            }
        }
        for (String locationId : locations.keySet()) {
            ZoneId zone = zones.getOrDefault(locationId, ZoneId.of("Europe/Dublin"));
            metrics.backfillHours(locationId);
            metrics.compact(locationId, LocalDate.now(clock.withZone(zone)));
        }
    }

    private static boolean on(Map<String, Boolean> flags, FeatureFlag flag) {
        return Boolean.TRUE.equals(flags.get(flag.wireName()));
    }
}
