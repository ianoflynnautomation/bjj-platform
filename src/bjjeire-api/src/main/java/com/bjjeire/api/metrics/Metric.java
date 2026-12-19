package com.bjjeire.api.metrics;

import com.bjjeire.api.web.FeatureFlag;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;

/**
 * The metric catalogue (ADR-0034). Each figure is a named, versioned definition, and the feature that owns its records.
 * A figure is computed nowhere else: {@link MetricDefinitions} holds the one rule a figure and its drill-down list both
 * read. Raise a version when its rule changes.
 */
public enum Metric {
    /** Members whose state is active, at their home location. */
    ACTIVE_MEMBERS("activeMembers", 1, FeatureFlag.GYM, false),
    /** Members added since Monday, not erased. */
    NEW_MEMBERS("newMembers", 1, FeatureFlag.GYM, false),
    /** Trial memberships that started since Monday and are still trials. */
    NEW_TRIALS("newTrials", 1, FeatureFlag.GYM, false),
    /** Sessions on the day that are not cancelled. */
    SESSIONS("sessions", 1, FeatureFlag.GYM, false),
    /** Attendance recorded for the day. */
    CHECK_INS("checkIns", 1, FeatureFlag.ATTENDANCE, false),
    /** Succeeded payments, month to date. */
    REVENUE("revenue", 1, FeatureFlag.BILLING, true),
    /** Failed payments, month to date. */
    FAILED_PAYMENTS("failedPayments", 1, FeatureFlag.BILLING, true),
    /** Members added in a period, not erased (slice S10). */
    JOINS("joins", 1, FeatureFlag.GYM, false),
    /** Memberships past their trial cancelled in a period. */
    CANCELLATIONS("cancellations", 1, FeatureFlag.GYM, false),
    /** Memberships, not on trial now, live when a period began. */
    ACTIVE_AT_START("activeAtStart", 1, FeatureFlag.GYM, false),
    /** Cancellations over memberships at the start, in basis points. Its records are the cancellations. */
    CHURN_RATE("churnRate", 1, FeatureFlag.GYM, false),
    /** Memberships that ended or were cancelled in a period, and the average days they lasted. */
    MEMBERSHIP_LENGTH("averageMembershipDays", 1, FeatureFlag.GYM, false),
    /** Members who joined in a period, by join month, and how many are active now. */
    RETENTION_BY_JOIN_MONTH("retentionByJoinMonth", 1, FeatureFlag.GYM, false),
    /** Check-ins by local hour and weekday; read from rollups only. */
    CHECK_INS_BY_HOUR("checkInsByHour", 1, FeatureFlag.ATTENDANCE, false),
    /** A class's check-ins against its places, per session. */
    AVERAGE_FILL("averageFill", 1, FeatureFlag.ATTENDANCE, false);

    private static final Set<Metric> TODAY =
            EnumSet.of(ACTIVE_MEMBERS, NEW_MEMBERS, NEW_TRIALS, SESSIONS, CHECK_INS, REVENUE, FAILED_PAYMENTS);

    private final String key;
    private final int version;
    private final FeatureFlag flag;
    private final boolean money;

    Metric(String key, int version, FeatureFlag flag, boolean money) {
        this.key = key;
        this.version = version;
        this.flag = flag;
        this.money = money;
    }

    /** @return the wire name, used in the dashboard and its drill-down route */
    public String key() {
        return key;
    }

    /** @return whether the today screen shows it, and its drill-down route answers for it */
    public boolean today() {
        return TODAY.contains(this);
    }

    /** @return the rule's version */
    public int version() {
        return version;
    }

    /** @return the feature whose records this counts; a location where it is off is left out */
    public FeatureFlag flag() {
        return flag;
    }

    /** @return whether only roles with {@code MONEY_FIGURES} may see it */
    public boolean money() {
        return money;
    }

    /**
     * @param key a wire name
     * @return the metric, or empty when the catalogue has none by that name
     */
    public static Optional<Metric> fromKey(String key) {
        for (Metric metric : values()) {
            if (metric.key.equals(key)) {
                return Optional.of(metric);
            }
        }
        return Optional.empty();
    }
}
