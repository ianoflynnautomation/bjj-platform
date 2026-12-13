package com.bjjeire.api.web;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Which stored flag a page row follows, which features an Essentials gym keeps, and which feature another one needs
 * (ADR-0032). The dependency that is stored can differ from the name the owner is shown: booking needs the timetable,
 * and the timetable is on wherever Gym is on.
 */
public final class FeatureCatalogue {
    /** Wire names an Essentials gym keeps on. Members and the timetable follow Gym. */
    public static final Set<String> ESSENTIALS = Set.of("Gym", "Attendance", "BeltTracking", "Dashboard");

    private static final Map<FeatureFlag, List<FeatureFlag>> DEPENDENCIES = Map.of(
            FeatureFlag.BOOKING, List.of(FeatureFlag.GYM),
            FeatureFlag.POINT_OF_SALE, List.of(FeatureFlag.BILLING),
            FeatureFlag.REVENUE_FORECASTING, List.of(FeatureFlag.BILLING),
            FeatureFlag.ATTENDANCE_ANALYTICS, List.of(FeatureFlag.ATTENDANCE),
            FeatureFlag.MEMBER_INSIGHTS, List.of(FeatureFlag.ATTENDANCE),
            FeatureFlag.FACILITY_ACCESS, List.of(FeatureFlag.ATTENDANCE));

    private static final Map<FeatureFlag, List<String>> DECLARED_NEEDS = Map.of(
            FeatureFlag.BOOKING, List.of("Timetable"),
            FeatureFlag.POINT_OF_SALE, List.of("Billing"),
            FeatureFlag.REVENUE_FORECASTING, List.of("Billing"),
            FeatureFlag.ATTENDANCE_ANALYTICS, List.of("Attendance"),
            FeatureFlag.MEMBER_INSIGHTS, List.of("Attendance"),
            FeatureFlag.FACILITY_ACCESS, List.of("Attendance"));

    private static final Set<FeatureFlag> INSIGHTS = Set.of(
            FeatureFlag.DASHBOARD,
            FeatureFlag.REPORTING,
            FeatureFlag.ATTENDANCE_ANALYTICS,
            FeatureFlag.REVENUE_FORECASTING,
            FeatureFlag.MEMBER_INSIGHTS);

    private static final List<PageRow> PAGE_ROWS = List.of(
            new PageRow("Members", "Gym"),
            new PageRow("Timetable", "Gym"),
            new PageRow("Attendance", null),
            new PageRow("BeltTracking", null),
            new PageRow("Billing", null),
            new PageRow("Booking", null),
            new PageRow("PointOfSale", null),
            new PageRow("FacilityAccess", null),
            new PageRow("MemberApp", null),
            new PageRow("Dashboard", null),
            new PageRow("Reporting", null),
            new PageRow("AttendanceAnalytics", null),
            new PageRow("RevenueForecasting", null),
            new PageRow("MemberInsights", null));

    private FeatureCatalogue() {}

    /**
     * One row of the features page. {@code follows} is the stored flag a derived row mirrors.
     *
     * @param feature wire name shown to the owner
     * @param follows stored flag, or null when this row is stored itself
     */
    public record PageRow(String feature, String follows) {}

    /**
     * Returns the features page, Members and Timetable first. Gym itself is not a row.
     *
     * @return page order
     */
    public static List<PageRow> pageRows() {
        return PAGE_ROWS;
    }

    /**
     * Tells whether a page name is Members or Timetable, which follow Gym and are not stored.
     *
     * @param feature wire name
     * @return true for those two rows
     */
    public static boolean followsGym(String feature) {
        return "Members".equals(feature) || "Timetable".equals(feature);
    }

    /**
     * Tells whether a flag is an Insights feature. Those are on for the whole organisation or off, and a feature they
     * need has to be on somewhere, not at every location.
     *
     * @param flag catalogue flag
     * @return true for an Insights flag
     */
    public static boolean insights(FeatureFlag flag) {
        return INSIGHTS.contains(flag);
    }

    /**
     * Returns the stored flags that have to be on. Booking's stored dependency is Gym.
     *
     * @param flag catalogue flag
     * @return dependencies, possibly empty
     */
    public static List<FeatureFlag> dependencies(FeatureFlag flag) {
        return DEPENDENCIES.getOrDefault(flag, List.of());
    }

    /**
     * Returns the names the owner is shown. Booking's name is Timetable.
     *
     * @param flag catalogue flag
     * @return display names, parallel to {@link #dependencies}
     */
    public static List<String> declaredNeeds(FeatureFlag flag) {
        return DECLARED_NEEDS.getOrDefault(flag, List.of());
    }

    /**
     * Returns the wire names of the stored organisation flags, in catalogue order.
     *
     * @return Gym and the other twelve
     */
    public static List<String> storedWireNames() {
        List<String> names = new ArrayList<>();
        for (FeatureFlag flag : FeatureFlag.values()) {
            if (flag.organisationSwitch()) {
                names.add(flag.wireName());
            }
        }
        return List.copyOf(names);
    }
}
