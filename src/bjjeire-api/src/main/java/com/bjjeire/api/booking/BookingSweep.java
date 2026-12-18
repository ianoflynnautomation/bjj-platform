package com.bjjeire.api.booking;

import com.bjjeire.api.web.FeatureFlag;
import com.bjjeire.api.web.FeatureFlagService;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Settles bookings of sessions that have ended, at locations where Booking is on: attended or a no-show (#9222), and a
 * trial visitor offered membership (#9244). One copy runs at a time (ShedLock, spec 008); the settlement is also safe
 * if two do.
 */
@Slf4j
@Component
@Profile("!seeder")
public class BookingSweep {
    private final BookingSettlement settlement;
    private final FeatureFlagService featureFlags;
    private final Clock clock;

    /** Wires the collaborators. */
    public BookingSweep(BookingSettlement settlement, FeatureFlagService featureFlags, Clock clock) {
        this.settlement = settlement;
        this.featureFlags = featureFlags;
        this.clock = clock;
    }

    /** Every 15 minutes, so a no-show is recorded soon after the class ends. */
    @Scheduled(cron = "${bjj-platform.booking.sweep-cron:0 */15 * * * *}", zone = "UTC")
    @SchedulerLock(name = "bookingSweep", lockAtMostFor = "PT10M")
    public void run() {
        runAt(clock.instant());
    }

    /** @param now the moment the sweep counts as */
    public void runAt(Instant now) {
        Set<String> locations = new LinkedHashSet<>();
        featureFlags.locations().forEach((locationId, flags) -> {
            if (Boolean.TRUE.equals(flags.get(FeatureFlag.BOOKING.wireName()))) {
                locations.add(locationId);
            }
        });
        if (locations.isEmpty()) {
            return;
        }
        int moved = settlement.settleEnded(now, locations);
        if (moved > 0) {
            log.info("Booking sweep settled {} booking(s)", moved);
        }
    }
}
