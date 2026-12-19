package com.bjjeire.api.memberhealth;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * The member health rules (spec 010 slice S12, research R4, ADR-0034). Fixed rules, never AI. Weeks count back from
 * today: week 0 is the last seven days.
 *
 * <ul>
 *   <li>A member's <b>usual</b> is their check-ins a week over the last 12 weeks, or over the weeks since they joined
 *       when fewer. Attendance is compared only once they have been a member for 4 weeks and their usual is above 0.
 *   <li><b>Drifting</b>: the last 4 weeks are under half their usual, or two or more risk signals: 2 or more missed
 *       bookings in 4 weeks, a failed payment in 4 weeks or a membership past due, a frozen membership, or more than
 *       twice the organisation's usual weeks between promotions since their last.
 *   <li><b>Thriving</b>: the last 8 weeks are at or above their usual, no risk signal, and one positive signal: ready
 *       for their next stripe or belt, a check-in in each of the last 8 weeks, or two years a member.
 *   <li><b>Steady</b>: everyone else.
 * </ul>
 *
 * Under-18s, and a member with no date of birth who has a guardian or whom someone else pays for, are left out before
 * anything is scored (FR-078). An opted-out member gets no label and no reasons (FR-086a).
 */
public final class HealthRules {
    public static final String THRIVING = "thriving";
    public static final String STEADY = "steady";
    public static final String DRIFTING = "drifting";
    /** In the history only: from that day the member was no longer labelled. */
    public static final String UNLABELLED = "unlabelled";

    /** The last 4 weeks are below the usual. {@code value} is their weekly rate, {@code usual} the usual. */
    public static final String ATTENDANCE_DOWN = "attendanceDown";
    /** The last 4 weeks are at the usual, to one decimal. */
    public static final String ATTENDANCE_USUAL = "attendanceUsual";
    /** The last 8 weeks are at or above the usual, for a thriving member. */
    public static final String ATTENDANCE_UP = "attendanceUp";
    /** No-shows and late cancellations in 4 weeks; {@code value} is how many. */
    public static final String MISSED_BOOKINGS = "missedBookings";
    /** Failed payments in 4 weeks, or a membership past due; {@code value} is how many. */
    public static final String FAILED_PAYMENTS = "failedPayments";
    /** A membership is frozen. */
    public static final String FROZEN = "frozen";
    /** Weeks since the last promotion ({@code value}) against the organisation's usual gap ({@code usual}). */
    public static final String NO_RECENT_PROMOTION = "noRecentPromotion";
    /** Ready for the next stripe or belt. */
    public static final String PROMOTION_READY = "promotionReady";
    /** A check-in in each of the last {@code value} weeks. */
    public static final String STREAK = "streak";
    /** A member for {@code value} weeks. */
    public static final String LONG_TENURE = "longTenure";

    static final int USUAL_WEEKS = 12;
    static final int RECENT_WEEKS = 4;
    static final int THRIVING_WEEKS = 8;
    static final int MIN_WEEKS = 4;
    static final int MISSED_BOOKINGS_RISK = 2;
    static final int PROMOTION_GAP_FACTOR = 2;
    static final int LONG_TENURE_WEEKS = 104;
    static final int ADULT_AGE = 18;

    private HealthRules() {}

    /**
     * Who the member is, as far as being scored goes.
     *
     * @param dateOfBirth absent when not given
     * @param hasGuardians whether a guardian is linked
     * @param paidForByOther whether someone other than the member pays for them
     * @param optedOut the member's own choice
     */
    public record Person(LocalDate dateOfBirth, boolean hasGuardians, boolean paidForByOther, boolean optedOut) {
        boolean child(LocalDate today) {
            // Without a date of birth, someone else answering for the member may mean a child: leave them out.
            if (dateOfBirth == null) {
                return hasGuardians || paidForByOther;
            }
            return dateOfBirth.plusYears(ADULT_AGE).isAfter(today);
        }
    }

    /**
     * What the rules read.
     *
     * @param weeklyCheckIns check-ins in week 0, 1, …; missing weeks count as 0
     * @param weeksKnown full weeks since the member joined, at most 12
     * @param missedBookings no-shows and late cancellations in 4 weeks
     * @param failedPayments failed payments in 4 weeks, plus one for each membership past due
     * @param frozen whether a membership is frozen
     * @param weeksSincePromotion since the last promotion or rank; absent without a rank
     * @param usualWeeksBetweenPromotions the organisation's median; absent when too few promotions to tell
     * @param promotionReady ready for the next stripe or belt in any system
     * @param tenureWeeks weeks since the member joined
     */
    public record Signals(
            int[] weeklyCheckIns,
            int weeksKnown,
            int missedBookings,
            int failedPayments,
            boolean frozen,
            Integer weeksSincePromotion,
            Integer usualWeeksBetweenPromotions,
            boolean promotionReady,
            int tenureWeeks) {
        public Signals {
            weeklyCheckIns = weeklyCheckIns == null ? new int[0] : weeklyCheckIns.clone();
        }

        int week(int index) {
            return index < weeklyCheckIns.length ? weeklyCheckIns[index] : 0;
        }

        double meanOver(int weeks) {
            int total = 0;
            for (int index = 0; index < weeks; index++) {
                total += week(index);
            }
            return (double) total / weeks;
        }
    }

    /**
     * One reason for a label.
     *
     * @param code what it is
     * @param value the member's figure, when it has one
     * @param usual what it is compared with, when it is
     */
    public record Reason(String code, Double value, Double usual) {}

    /**
     * The outcome for one member.
     *
     * @param excluded a child: no record at all
     * @param optedOut opted out: a record that says so and nothing else
     * @param label the label; null when excluded or opted out
     * @param reasons the reasons, attendance first, then risk signals, then positive signals
     */
    public record Assessment(boolean excluded, boolean optedOut, String label, List<Reason> reasons) {
        public Assessment {
            reasons = List.copyOf(reasons);
        }
    }

    /**
     * @param person who the member is
     * @param signals what was read about them
     * @param today the location's day
     * @return the label and its reasons, or why there is none
     */
    public static Assessment assess(Person person, Signals signals, LocalDate today) {
        if (person.child(today)) {
            return new Assessment(true, false, null, List.of());
        }
        if (person.optedOut()) {
            return new Assessment(false, true, null, List.of());
        }
        List<Reason> risks = risks(signals);
        Integer usualWeeks = usualWeeks(signals);
        if (usualWeeks == null) {
            String label = risks.size() >= 2 ? DRIFTING : STEADY;
            return new Assessment(false, false, label, risks);
        }
        double usual = signals.meanOver(usualWeeks);
        double recent = signals.meanOver(RECENT_WEEKS);
        Reason attendance = new Reason(
                round(recent) < round(usual) ? ATTENDANCE_DOWN : ATTENDANCE_USUAL, round(recent), round(usual));
        if (recent < usual / 2) {
            List<Reason> reasons = new ArrayList<>();
            reasons.add(attendance);
            reasons.addAll(risks);
            return new Assessment(false, false, DRIFTING, reasons);
        }
        if (risks.size() >= 2) {
            return new Assessment(false, false, DRIFTING, risks);
        }
        List<Reason> positives = positives(signals);
        boolean upOverEight = signals.weeksKnown() >= THRIVING_WEEKS && signals.meanOver(THRIVING_WEEKS) >= usual;
        if (upOverEight && risks.isEmpty() && !positives.isEmpty()) {
            List<Reason> reasons = new ArrayList<>();
            reasons.add(new Reason(ATTENDANCE_UP, round(signals.meanOver(THRIVING_WEEKS)), round(usual)));
            reasons.addAll(positives);
            return new Assessment(false, false, THRIVING, reasons);
        }
        List<Reason> reasons = new ArrayList<>();
        reasons.add(attendance);
        reasons.addAll(risks);
        return new Assessment(false, false, STEADY, reasons);
    }

    /** The weeks the usual is read over, or null when attendance is not compared. */
    private static Integer usualWeeks(Signals signals) {
        if (signals.weeksKnown() < MIN_WEEKS) {
            return null;
        }
        int weeks = Math.min(USUAL_WEEKS, signals.weeksKnown());
        return signals.meanOver(weeks) > 0 ? weeks : null;
    }

    private static List<Reason> risks(Signals signals) {
        List<Reason> risks = new ArrayList<>();
        if (signals.missedBookings() >= MISSED_BOOKINGS_RISK) {
            risks.add(new Reason(MISSED_BOOKINGS, (double) signals.missedBookings(), null));
        }
        if (signals.failedPayments() > 0) {
            risks.add(new Reason(FAILED_PAYMENTS, (double) signals.failedPayments(), null));
        }
        if (signals.frozen()) {
            risks.add(new Reason(FROZEN, null, null));
        }
        Integer since = signals.weeksSincePromotion();
        Integer gap = signals.usualWeeksBetweenPromotions();
        if (since != null && gap != null && gap > 0 && since > PROMOTION_GAP_FACTOR * gap) {
            risks.add(new Reason(NO_RECENT_PROMOTION, (double) since, (double) gap));
        }
        return risks;
    }

    private static List<Reason> positives(Signals signals) {
        List<Reason> positives = new ArrayList<>();
        if (signals.promotionReady()) {
            positives.add(new Reason(PROMOTION_READY, null, null));
        }
        boolean streak = true;
        for (int week = 0; week < THRIVING_WEEKS; week++) {
            streak &= signals.week(week) > 0;
        }
        if (streak) {
            positives.add(new Reason(STREAK, (double) THRIVING_WEEKS, null));
        }
        if (signals.tenureWeeks() >= LONG_TENURE_WEEKS) {
            positives.add(new Reason(LONG_TENURE, (double) signals.tenureWeeks(), null));
        }
        return positives;
    }

    private static double round(double value) {
        return Math.round(value * 10) / 10.0;
    }
}
