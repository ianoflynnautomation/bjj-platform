package com.bjjeire.api.access;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.membership.AccessWindow;
import com.bjjeire.api.membership.Membership;
import com.bjjeire.api.membership.MembershipPlan;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Access windows and refusal reasons, in the location's time zone ({@code #9260}, {@code #9261}). The clock instant is
 * {@code 2026-05-31T00:00:00Z}: Sunday 01:00 in Dublin, Saturday 20:00 in New York.
 */
class AccessRulesTest {
    private static final Instant AT = Instant.parse("2026-05-31T00:00:00Z");
    private static final ZoneId DUBLIN = ZoneId.of("Europe/Dublin");
    private static final ZoneId NEW_YORK = ZoneId.of("America/New_York");
    private static final String DUBLIN_ID = "bbbbbbbbbbbbbbbbbbbbbbbb";
    private static final String NEW_YORK_ID = "cccccccccccccccccccccccc";

    @Test
    @Tag("#9260")
    void shouldAllowAnActiveMembershipInsideTheLocationWindow() {
        MembershipPlan plan = plan(DUBLIN_ID, window(DUBLIN_ID, 7, "00:30", "02:00"));

        AccessRules.Decision decision = decide(List.of(covered(active(), plan)), DUBLIN_ID, DUBLIN, false);

        assertThat(decision.allowed()).isTrue();
        assertThat(decision.reason()).isNull();
    }

    @Test
    @Tag("#9260")
    void shouldJudgeTheSameInstantByEachLocationClock() {
        MembershipPlan plan = plan(DUBLIN_ID, window(DUBLIN_ID, 7, "00:30", "02:00"));
        plan.setLocationIds(List.of(DUBLIN_ID, NEW_YORK_ID));
        plan.getAccessWindows().add(window(NEW_YORK_ID, 6, "19:00", "21:00"));

        assertThat(decide(List.of(covered(active(), plan)), DUBLIN_ID, DUBLIN, false)
                        .allowed())
                .isTrue();
        assertThat(decide(List.of(covered(active(), plan)), NEW_YORK_ID, NEW_YORK, false)
                        .allowed())
                .isTrue();
        assertThat(decide(List.of(covered(active(), plan)), NEW_YORK_ID, DUBLIN, false)
                        .reason())
                .isEqualTo(AccessEvent.OUTSIDE_HOURS);
    }

    @Test
    @Tag("#9260")
    void shouldTreatAPlanWithNoWindowsAsOpenAtACoveredLocation() {
        MembershipPlan plan = plan(DUBLIN_ID);

        assertThat(decide(List.of(covered(active(), plan)), DUBLIN_ID, DUBLIN, false)
                        .allowed())
                .isTrue();
    }

    @Test
    @Tag("#9260")
    void shouldLetAnyAllowingMembershipWin() {
        MembershipPlan plan = plan(DUBLIN_ID);
        plan.setAnyOpenHours(true);

        AccessRules.Decision decision = decide(
                List.of(covered(state(Membership.FROZEN), plan), covered(active(), plan)), DUBLIN_ID, DUBLIN, false);

        assertThat(decision.allowed()).isTrue();
    }

    @Test
    @Tag("#9261")
    void shouldRefuseOutsideTheWindowAndIgnoreAnOvernightOrUnreadableWindow() {
        MembershipPlan closed = plan(DUBLIN_ID, window(DUBLIN_ID, 7, "10:00", "12:00"));
        assertThat(decide(List.of(covered(active(), closed)), DUBLIN_ID, DUBLIN, false)
                        .reason())
                .isEqualTo(AccessEvent.OUTSIDE_HOURS);

        MembershipPlan overnight = plan(DUBLIN_ID, window(DUBLIN_ID, 7, "22:00", "06:00"));
        assertThat(decide(List.of(covered(active(), overnight)), DUBLIN_ID, DUBLIN, false)
                        .reason())
                .isEqualTo(AccessEvent.OUTSIDE_HOURS);

        MembershipPlan unreadable = plan(DUBLIN_ID, window(DUBLIN_ID, 7, "morning", "noon"));
        assertThat(decide(List.of(covered(active(), unreadable)), DUBLIN_ID, DUBLIN, false)
                        .reason())
                .isEqualTo(AccessEvent.OUTSIDE_HOURS);
    }

    @Test
    @Tag("#9261")
    void shouldRankFrozenAboveCancelledPastDueOutsideHoursAndNotCovered() {
        MembershipPlan plan = open(DUBLIN_ID);
        assertThat(reason(state(Membership.FROZEN), plan)).isEqualTo(AccessEvent.FROZEN);
        assertThat(reason(state(Membership.CANCELLED), plan)).isEqualTo(AccessEvent.CANCELLED);
        assertThat(reason(state(Membership.ENDED), plan)).isEqualTo(AccessEvent.CANCELLED);

        Membership pastDue = state(Membership.PAST_DUE);
        pastDue.setNextBillingOn(LocalDate.parse("2026-05-24"));
        assertThat(reason(pastDue, plan)).isEqualTo(AccessEvent.PAST_DUE);

        MembershipPlan elsewhere = open(NEW_YORK_ID);
        assertThat(reason(active(), elsewhere)).isEqualTo(AccessEvent.NOT_COVERED);

        AccessRules.Decision strongest = decide(
                List.of(
                        covered(state(Membership.CANCELLED), plan),
                        covered(pastDue, plan),
                        covered(state(Membership.FROZEN), plan)),
                DUBLIN_ID,
                DUBLIN,
                false);
        assertThat(strongest.reason()).isEqualTo(AccessEvent.FROZEN);
    }

    @Test
    @Tag("#9261")
    void shouldRefusePastDueOnlyAfterTheGraceAndOnlyWhenThePolicySaysSo() {
        MembershipPlan plan = open(DUBLIN_ID);
        Membership due = state(Membership.PAST_DUE);
        due.setNextBillingOn(LocalDate.parse("2026-05-25"));

        assertThat(AccessRules.decide(List.of(covered(due, plan)), DUBLIN_ID, AT, DUBLIN, false, true, 7)
                        .allowed())
                .isTrue();
        due.setNextBillingOn(null);
        assertThat(AccessRules.decide(List.of(covered(due, plan)), DUBLIN_ID, AT, DUBLIN, false, true, 7)
                        .reason())
                .isEqualTo(AccessEvent.PAST_DUE);
        due.setNextBillingOn(LocalDate.parse("2026-05-24"));
        assertThat(AccessRules.decide(List.of(covered(due, plan)), DUBLIN_ID, AT, DUBLIN, false, false, 7)
                        .allowed())
                .isTrue();
    }

    @Test
    @Tag("#9214")
    void shouldCountTheGraceFromTheUnpaidInvoiceWhenBillingMarkedItPastDue() {
        MembershipPlan plan = open(DUBLIN_ID);
        Membership due = state(Membership.PAST_DUE);
        // The billing run moved the next billing date on when it raised the unpaid invoice due on 24 May.
        due.setNextBillingOn(LocalDate.parse("2026-06-24"));
        due.setPastDueSince(LocalDate.parse("2026-05-24"));

        assertThat(AccessRules.decide(List.of(covered(due, plan)), DUBLIN_ID, AT, DUBLIN, false, true, 7)
                        .reason())
                .isEqualTo(AccessEvent.PAST_DUE);
        due.setPastDueSince(LocalDate.parse("2026-05-25"));
        assertThat(AccessRules.decide(List.of(covered(due, plan)), DUBLIN_ID, AT, DUBLIN, false, true, 7)
                        .allowed())
                .as("still inside the grace")
                .isTrue();
    }

    @Test
    @Tag("#9261")
    void shouldRefuseAClassPackWithNothingLeftOnlyForAClass() {
        MembershipPlan pack = open(DUBLIN_ID);
        pack.setKind(MembershipPlan.CLASS_PACK);
        Membership empty = active();
        empty.setClassesLeft(0);

        assertThat(decide(List.of(covered(empty, pack)), DUBLIN_ID, DUBLIN, true)
                        .reason())
                .isEqualTo(AccessEvent.NOT_COVERED);
        assertThat(decide(List.of(covered(empty, pack)), DUBLIN_ID, DUBLIN, false)
                        .allowed())
                .isTrue();
        empty.setClassesLeft(1);
        assertThat(decide(List.of(covered(empty, pack)), DUBLIN_ID, DUBLIN, true)
                        .allowed())
                .isTrue();
    }

    @Test
    @Tag("#9260")
    void shouldAllowTrialAndCancellingMemberships() {
        MembershipPlan plan = open(DUBLIN_ID);

        assertThat(reason(state(Membership.TRIAL), plan)).isNull();
        assertThat(reason(state(Membership.CANCELLING), plan)).isNull();
    }

    private static String reason(Membership membership, MembershipPlan plan) {
        return decide(List.of(covered(membership, plan)), DUBLIN_ID, DUBLIN, false)
                .reason();
    }

    private static AccessRules.Decision decide(
            List<AccessRules.Covered> covered, String locationId, ZoneId zone, boolean session) {
        return AccessRules.decide(covered, locationId, AT, zone, session, true, 7);
    }

    private static AccessRules.Covered covered(Membership membership, MembershipPlan plan) {
        return new AccessRules.Covered(membership, plan);
    }

    private static Membership active() {
        return state(Membership.ACTIVE);
    }

    private static Membership state(String state) {
        return Membership.builder().state(state).build();
    }

    private static MembershipPlan open(String locationId) {
        MembershipPlan plan = plan(locationId);
        plan.setAnyOpenHours(true);
        return plan;
    }

    private static MembershipPlan plan(String locationId, AccessWindow... windows) {
        return MembershipPlan.builder()
                .locationIds(new java.util.ArrayList<>(List.of(locationId)))
                .accessWindows(new java.util.ArrayList<>(List.of(windows)))
                .kind(MembershipPlan.RECURRING)
                .build();
    }

    private static AccessWindow window(String locationId, int weekday, String from, String to) {
        return new AccessWindow(locationId, weekday, from, to);
    }
}
