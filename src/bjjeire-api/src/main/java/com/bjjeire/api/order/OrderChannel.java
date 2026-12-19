package com.bjjeire.api.order;

/**
 * Where an order was made (spec 010 slice S9, #9251). Wire values are UPPER_SNAKE; a stored order without one is
 * online.
 */
public enum OrderChannel {
    /** The shop's own checkout. */
    ONLINE,
    /** A merch sale at the front desk, paid through the gym's ledger. */
    POS
}
