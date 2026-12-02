package com.bjjeire.api.order;

/**
 * The period the organiser's dashboard covers (#6022). Each counts whole Irish calendar days ending today;
 * {@link #CUSTOM} takes two dates.
 */
public enum DashboardPeriod {
    TODAY,
    LAST_7_DAYS,
    LAST_30_DAYS,
    THIS_YEAR,
    CUSTOM
}
