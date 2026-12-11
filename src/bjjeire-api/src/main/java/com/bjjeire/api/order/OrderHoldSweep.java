package com.bjjeire.api.order;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Fallback for a missed {@code checkout.session.expired} event (FR-011): ends lapsed unpaid holds and gives their stock
 * back. One copy runs the sweep at a time. Each order is still expired by a guarded single-document update.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderHoldSweep {
    private final OrderService orderService;

    @Scheduled(
            initialDelayString = "${bjj-platform.order.hold-sweep-initial-delay:PT1M}",
            fixedDelayString = "${bjj-platform.order.hold-sweep-interval:PT1M}")
    @SchedulerLock(name = "orderHoldSweep", lockAtMostFor = "PT15M")
    public void sweep() {
        try {
            int expired = orderService.expireLapsedHolds();
            if (expired > 0) {
                log.info("Order hold sweep expired {} unpaid order(s)", expired);
            }
        } catch (RuntimeException failed) {
            log.error("Order hold sweep failed", failed);
        }
    }
}
