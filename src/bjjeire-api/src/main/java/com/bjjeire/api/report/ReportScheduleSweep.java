package com.bjjeire.api.report;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Mails the scheduled reports due today (research R12). One copy runs at a time (spec 008), and each schedule claims
 * its period before mailing, so a period is sent once.
 */
@Component
@Profile("!seeder")
public class ReportScheduleSweep {
    private final ReportService reports;
    private final Clock clock;

    /** Wires the collaborators. */
    public ReportScheduleSweep(ReportService reports, Clock clock) {
        this.reports = reports;
        this.clock = clock;
    }

    /** Daily at 06:00 UTC: sends what is due on the UTC date. */
    @Scheduled(cron = "${bjj-platform.report.schedule-sweep-cron:0 0 6 * * *}", zone = "UTC")
    @SchedulerLock(name = "reportScheduleSweep", lockAtMostFor = "PT30M")
    public void sweep() {
        reports.sendDue(LocalDate.now(clock.withZone(ZoneOffset.UTC)));
    }
}
