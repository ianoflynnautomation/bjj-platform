package com.bjjeire.api.memberapp;

import com.bjjeire.api.belt.PromotionRecorded;
import com.bjjeire.api.billing.PaymentFailed;
import com.bjjeire.api.booking.BookingConfirmed;
import com.bjjeire.api.booking.WaitlistPlaceOpened;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * The members' app hears four events (ADR-0017: ids only). Each listener is safe to run twice: the notifier records the
 * delivery before it sends.
 */
@Component
public class MemberAppListeners {
    private final MemberAppNotifier notifier;

    /** @param notifier push, then email */
    public MemberAppListeners(MemberAppNotifier notifier) {
        this.notifier = notifier;
    }

    /** A place was taken. */
    @ApplicationModuleListener
    public void onBookingConfirmed(BookingConfirmed event) {
        notifier.onBookingConfirmed(event);
    }

    /** Someone moved off the waitlist into a place. */
    @ApplicationModuleListener
    public void onWaitlistPlaceOpened(WaitlistPlaceOpened event) {
        notifier.onWaitlistPlaceOpened(event);
    }

    /** A charge failed. */
    @ApplicationModuleListener
    public void onPaymentFailed(PaymentFailed event) {
        notifier.onPaymentFailed(event);
    }

    /** A promotion was stored. */
    @ApplicationModuleListener
    public void onPromotionRecorded(PromotionRecorded event) {
        notifier.onPromotionRecorded(event);
    }
}
