package com.bjjeire.api.pos;

import com.bjjeire.api.billing.PaymentFailed;
import com.bjjeire.api.billing.PaymentSucceeded;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Point of sale's reactions to the ledger's events (ADR-0017: ids only). A payment that is no sale's changes nothing.
 */
@Component
class PosListeners {
    private final SaleCompletion completion;

    PosListeners(SaleCompletion completion) {
        this.completion = completion;
    }

    /** A reader payment went through (#9250). */
    @ApplicationModuleListener
    public void onPaymentSucceeded(PaymentSucceeded event) {
        completion.paid(event.paymentId());
    }

    /** A reader payment was declined: the sale stays open (T155). */
    @ApplicationModuleListener
    public void onPaymentFailed(PaymentFailed event) {
        completion.readerFailed(event.paymentId());
    }
}
