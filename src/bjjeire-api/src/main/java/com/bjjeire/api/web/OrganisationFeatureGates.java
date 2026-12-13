package com.bjjeire.api.web;

import com.bjjeire.api.common.ApiRoutes;
import java.util.List;

/** The Gym and Insights route families. Controllers arrive in later slices; the gates are already in front of them. */
public final class OrganisationFeatureGates {
    public static final List<OrganisationFeatureGate> ALL = List.of(
            gate(FeatureFlag.GYM, ApiRoutes.GYM_PREFIXES, "Gym is switched off."),
            gate(FeatureFlag.ATTENDANCE, ApiRoutes.ATTENDANCE_PREFIXES, "Attendance is switched off."),
            gate(FeatureFlag.FACILITY_ACCESS, ApiRoutes.ACCESS_PREFIXES, "Facility access is switched off."),
            gate(FeatureFlag.BELT_TRACKING, ApiRoutes.BELT_PREFIXES, "Belt tracking is switched off."),
            gate(FeatureFlag.BILLING, ApiRoutes.BILLING_PREFIXES, "Billing is switched off."),
            gate(FeatureFlag.BOOKING, ApiRoutes.BOOKING_PREFIXES, "Booking is switched off."),
            gate(FeatureFlag.MEMBER_APP, ApiRoutes.MEMBER_APP_PREFIXES, "The member app is switched off."),
            gate(FeatureFlag.POINT_OF_SALE, ApiRoutes.POS_PREFIXES, "Point of sale is switched off."),
            gate(FeatureFlag.DASHBOARD, ApiRoutes.DASHBOARD_PREFIXES, "The dashboard is switched off."),
            gate(FeatureFlag.REPORTING, ApiRoutes.REPORT_PREFIXES, "Reporting is switched off."),
            gate(
                    FeatureFlag.ATTENDANCE_ANALYTICS,
                    ApiRoutes.ATTENDANCE_ANALYTICS_PREFIXES,
                    "Attendance analytics is switched off."),
            gate(FeatureFlag.REVENUE_FORECASTING, ApiRoutes.FORECAST_PREFIXES, "Revenue forecasting is switched off."),
            gate(FeatureFlag.MEMBER_INSIGHTS, ApiRoutes.MEMBER_INSIGHTS_PREFIXES, "Member insights is switched off."));

    private OrganisationFeatureGates() {}

    private static OrganisationFeatureGate gate(FeatureFlag flag, List<String> prefixes, String detail) {
        return new OrganisationFeatureGate(flag, prefixes, detail);
    }
}
