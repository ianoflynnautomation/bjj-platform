package com.bjjeire.api.organisation;

/** How far a payee's Stripe account has got (spec 007 #9120). */
public enum PayeeState {
    /** No account yet. */
    NOT_CONNECTED,
    /** Onboarding started; Stripe does not yet report charges enabled. Nothing is paid to it. */
    PENDING,
    /** Stripe reports charges enabled. New sales are paid to it. */
    CONNECTED
}
