package com.bjjeire.api.billing;

import com.bjjeire.api.organisation.LocationGuard;
import com.bjjeire.api.web.FeatureFlag;
import com.bjjeire.api.web.FeatureFlagService;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * The daily billing run (ADR-0033). At every location where Billing is on it raises the periods that have come due,
 * then charges each open invoice whose next attempt is today or earlier. One copy runs at a time (ShedLock, spec 008);
 * the ledger is also safe if two do.
 */
@Slf4j
@Component
@Profile("!seeder")
public class BillingRun {
    private final BillingLedger ledger;
    private final FeatureFlagService featureFlags;
    private final LocationGuard locationGuard;
    private final Clock clock;

    /** Wires the collaborators. */
    public BillingRun(BillingLedger ledger, FeatureFlagService featureFlags, LocationGuard locationGuard, Clock clock) {
        this.ledger = ledger;
        this.featureFlags = featureFlags;
        this.locationGuard = locationGuard;
        this.clock = clock;
    }

    /** Early each morning, before the gyms open. */
    @Scheduled(cron = "${bjj-platform.billing.run-cron:0 15 4 * * *}", zone = "UTC")
    @SchedulerLock(name = "billingRun", lockAtMostFor = "PT30M")
    public void run() {
        runAt(clock.instant());
    }

    /**
     * Runs as at {@code now}. Each location's day is its own time zone's.
     *
     * @param now the moment the run counts as
     */
    public void runAt(Instant now) {
        Map<String, ZoneId> zones = locationGuard.zones();
        for (Map.Entry<String, Map<String, Boolean>> location :
                featureFlags.locations().entrySet()) {
            if (!Boolean.TRUE.equals(location.getValue().get(FeatureFlag.BILLING.wireName()))) {
                continue;
            }
            String locationId = location.getKey();
            LocalDate today = now.atZone(zones.getOrDefault(locationId, ZoneId.of("Europe/Dublin")))
                    .toLocalDate();
            int raised = ledger.raiseDue(locationId, today, now);
            ledger.chargeDue(locationId, today, now);
            if (raised > 0) {
                log.info("Billing run raised {} invoice(s) at location {} for {}", raised, locationId, today);
            }
        }
    }
}
