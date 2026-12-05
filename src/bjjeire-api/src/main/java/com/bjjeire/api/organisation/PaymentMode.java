package com.bjjeire.api.organisation;

/** Where the organisation's takings are paid. Switching is a later slice; the move starts at {@link #CENTRAL}. */
public enum PaymentMode {
    CENTRAL,
    PER_LOCATION
}
