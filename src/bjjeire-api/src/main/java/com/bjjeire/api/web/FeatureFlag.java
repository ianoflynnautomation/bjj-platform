package com.bjjeire.api.web;

import java.util.Optional;

/**
 * Catalogue flags served to the SPA.
 *
 * <p>The wire name is the JSON key of {@code GET /api/v1/featureflag}. Renaming one is a breaking API change. Removing
 * one is a delete here and in the SPA catalogue.
 */
public enum FeatureFlag {
    /** In-house competitions, accounts and sign-ups. Off unless an environment enables it (ADR-0013). */
    COMPETITIONS("Competitions"),
    /** BJJ Éire merch: products, basket, guest checkout and the organiser's shop admin. Off by default (ADR-0016). */
    MERCH("Merch"),
    /** Members, plans and the timetable. The stored switch behind the Members and Timetable rows (ADR-0032). */
    GYM("Gym"),
    /** Check-in and the roll. */
    ATTENDANCE("Attendance"),
    /** Ranks, requirements and promotions. */
    BELT_TRACKING("BeltTracking"),
    /** Recurring card or bank payments, invoices and receipts. */
    BILLING("Billing"),
    /** Class places, waitlists, private lessons and trials. */
    BOOKING("Booking"),
    /** Selling at the front desk. */
    POINT_OF_SALE("PointOfSale"),
    /** Whether a member may enter, and the access log. */
    FACILITY_ACCESS("FacilityAccess"),
    /** The installable app members use on their phone. */
    MEMBER_APP("MemberApp"),
    /** One screen for where the gym stands today. */
    DASHBOARD("Dashboard"),
    /** Revenue, retention and attendance reports. */
    REPORTING("Reporting"),
    /** Peak hours, class trends and which sessions fill. */
    ATTENDANCE_ANALYTICS("AttendanceAnalytics"),
    /** Where income lands by the financial year end, from billing. */
    REVENUE_FORECASTING("RevenueForecasting"),
    /** Who is thriving and who is drifting. */
    MEMBER_INSIGHTS("MemberInsights");

    private final String wireName;

    FeatureFlag(String wireName) {
        this.wireName = wireName;
    }

    /**
     * Returns the PascalCase contract name.
     *
     * @return JSON key
     */
    public String wireName() {
        return wireName;
    }

    /**
     * Tells whether the owner switches this flag. Competitions and merch stay deployment flags (ADR-0032).
     *
     * @return false for {@link #COMPETITIONS} and {@link #MERCH}
     */
    public boolean organisationSwitch() {
        return this != COMPETITIONS && this != MERCH;
    }

    /**
     * Resolves a wire name.
     *
     * @param wireName PascalCase key
     * @return the flag, or empty when the name is not in the catalogue
     */
    public static Optional<FeatureFlag> fromWire(String wireName) {
        if (wireName == null) {
            return Optional.empty();
        }
        for (FeatureFlag flag : values()) {
            if (flag.wireName.equals(wireName)) {
                return Optional.of(flag);
            }
        }
        return Optional.empty();
    }
}
