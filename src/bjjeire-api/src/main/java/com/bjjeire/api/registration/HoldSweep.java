package com.bjjeire.api.registration;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Fallback for a missed {@code checkout.session.expired} event (research R4): ends lapsed unpaid holds. One copy runs
 * the sweep at a time. Each sign-up is still expired by a guarded single-document update, so a lock that expires
 * mid-run does not release the same place twice. The sweep sends no mail.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class HoldSweep {
    private final RegistrationService registrationService;

    @Scheduled(
            initialDelayString = "${bjj-platform.registration.hold-sweep-initial-delay:PT1M}",
            fixedDelayString = "${bjj-platform.registration.hold-sweep-interval:PT1M}")
    @SchedulerLock(name = "holdSweep", lockAtMostFor = "PT15M")
    public void sweep() {
        try {
            int expired = registrationService.expireLapsedHolds();
            if (expired > 0) {
                log.info("Hold sweep expired {} unpaid sign-up(s)", expired);
            }
        } catch (RuntimeException failed) {
            log.error("Hold sweep failed", failed);
        }
    }
}
