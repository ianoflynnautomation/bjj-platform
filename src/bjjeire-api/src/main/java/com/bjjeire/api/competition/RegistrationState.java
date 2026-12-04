package com.bjjeire.api.competition;

/** Whether a competition takes sign-ups right now. Computed on every read, never stored. */
public enum RegistrationState {
    NOT_OPEN,
    OPEN,
    CLOSED,
    FULL
}
