package com.bjjeire.api.access;

import com.bjjeire.api.membership.AccessWindow;
import com.bjjeire.api.membership.Membership;
import com.bjjeire.api.membership.MembershipPlan;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * Whether a membership lets a member in at a location and a local time (spec 010 US7). Pure: the same inputs always
 * give the same decision. An allowing membership wins. Otherwise the strongest refusal wins: frozen, then cancelled,
 * past due, outside hours, then not covered.
 */
public final class AccessRules {
    private AccessRules() {}

    /**
     * One membership and the plan it is on.
     *
     * @param membership the member's membership
     * @param plan that membership's plan
     */
    public record Covered(Membership membership, MembershipPlan plan) {}

    /**
     * @param outcome {@code allowed} or {@code refused}
     * @param reason a refusal reason, or null when allowed
     */
    public record Decision(String outcome, String reason) {
        public static Decision allow() {
            return new Decision(AccessEvent.ALLOWED, null);
        }

        public static Decision refuse(String reason) {
            return new Decision(AccessEvent.REFUSED, reason);
        }

        public boolean allowed() {
            return AccessEvent.ALLOWED.equals(outcome);
        }
    }

    /**
     * @param covered the member's memberships, possibly empty
     * @param locationId where they are trying to enter
     * @param at when, interpreted in {@code zone}
     * @param zone the location's time zone
     * @param sessionCheckIn true when the attempt names a class
     * @param pastDueRefuses the owner's policy
     * @param pastDueRefuseAfterDays days after {@code nextBillingOn} before a past-due membership is refused
     * @return the decision
     */
    public static Decision decide(
            List<Covered> covered,
            String locationId,
            Instant at,
            ZoneId zone,
            boolean sessionCheckIn,
            boolean pastDueRefuses,
            int pastDueRefuseAfterDays) {
        Decision strongest = Decision.refuse(AccessEvent.NOT_COVERED);
        for (Covered one : covered) {
            Decision decision = one(one, locationId, at, zone, sessionCheckIn, pastDueRefuses, pastDueRefuseAfterDays);
            if (decision.allowed()) {
                return decision;
            }
            if (rank(decision.reason()) > rank(strongest.reason())) {
                strongest = decision;
            }
        }
        return strongest;
    }

    private static Decision one(
            Covered covered,
            String locationId,
            Instant at,
            ZoneId zone,
            boolean sessionCheckIn,
            boolean pastDueRefuses,
            int pastDueRefuseAfterDays) {
        if (!covers(covered.plan(), locationId)) {
            return Decision.refuse(AccessEvent.NOT_COVERED);
        }
        Decision blocked = stateDecision(covered.membership(), at, zone, pastDueRefuses, pastDueRefuseAfterDays);
        if (blocked != null) {
            return blocked;
        }
        if (sessionCheckIn && packEmpty(covered)) {
            return Decision.refuse(AccessEvent.NOT_COVERED);
        }
        if (!withinHours(covered.plan(), locationId, at, zone)) {
            return Decision.refuse(AccessEvent.OUTSIDE_HOURS);
        }
        return Decision.allow();
    }

    /** Null when the state may enter, including a past-due membership still inside the grace. */
    private static Decision stateDecision(
            Membership membership, Instant at, ZoneId zone, boolean pastDueRefuses, int pastDueRefuseAfterDays) {
        String state = membership.getState();
        if (Membership.FROZEN.equals(state)) {
            return Decision.refuse(AccessEvent.FROZEN);
        }
        if (Membership.CANCELLED.equals(state) || Membership.ENDED.equals(state)) {
            return Decision.refuse(AccessEvent.CANCELLED);
        }
        if (Membership.PAST_DUE.equals(state)) {
            return pastDueBlocks(membership, at, zone, pastDueRefuses, pastDueRefuseAfterDays)
                    ? Decision.refuse(AccessEvent.PAST_DUE)
                    : null;
        }
        if (entering(state)) {
            return null;
        }
        return Decision.refuse(AccessEvent.NOT_COVERED);
    }

    private static boolean pastDueBlocks(
            Membership membership, Instant at, ZoneId zone, boolean pastDueRefuses, int pastDueRefuseAfterDays) {
        if (!pastDueRefuses) {
            return false;
        }
        // The unpaid invoice's due date when billing marked it; a hand-billed membership counts from its billing date.
        LocalDate billing =
                membership.getPastDueSince() != null ? membership.getPastDueSince() : membership.getNextBillingOn();
        if (billing == null) {
            return true;
        }
        LocalDate local = at.atZone(zone).toLocalDate();
        return !local.isBefore(billing.plusDays(pastDueRefuseAfterDays));
    }

    private static boolean entering(String state) {
        return Membership.ACTIVE.equals(state) || Membership.TRIAL.equals(state) || Membership.CANCELLING.equals(state);
    }

    private static boolean covers(MembershipPlan plan, String locationId) {
        return plan.getLocationIds() != null && plan.getLocationIds().contains(locationId);
    }

    private static boolean packEmpty(Covered covered) {
        if (!MembershipPlan.CLASS_PACK.equals(covered.plan().getKind())) {
            return false;
        }
        Integer left = covered.membership().getClassesLeft();
        return left == null || left <= 0;
    }

    /** @return true when the plan puts no hour limit on this entry, or a window covers the local time */
    public static boolean withinHours(MembershipPlan plan, String locationId, Instant at, ZoneId zone) {
        if (plan.isAnyOpenHours()
                || plan.getAccessWindows() == null
                || plan.getAccessWindows().isEmpty()) {
            return true;
        }
        ZonedDateTime local = at.atZone(zone);
        int weekday = local.getDayOfWeek().getValue();
        LocalTime time = local.toLocalTime();
        for (AccessWindow window : plan.getAccessWindows()) {
            if (windowMatches(window, locationId, weekday, time)) {
                return true;
            }
        }
        return false;
    }

    private static boolean windowMatches(AccessWindow window, String locationId, int weekday, LocalTime time) {
        if (window == null || !locationId.equals(window.locationId()) || window.weekday() != weekday) {
            return false;
        }
        LocalTime from = parse(window.from());
        LocalTime to = parse(window.to());
        if (from == null || to == null || !to.isAfter(from)) {
            return false;
        }
        return !time.isBefore(from) && time.isBefore(to);
    }

    private static LocalTime parse(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalTime.parse(value);
        } catch (DateTimeParseException unreadable) {
            return null;
        }
    }

    private static int rank(String reason) {
        if (AccessEvent.FROZEN.equals(reason)) {
            return 5;
        }
        if (AccessEvent.CANCELLED.equals(reason)) {
            return 4;
        }
        if (AccessEvent.PAST_DUE.equals(reason)) {
            return 3;
        }
        if (AccessEvent.OUTSIDE_HOURS.equals(reason)) {
            return 2;
        }
        return 1;
    }
}
