package com.bjjeire.api.memberhealth;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.memberhealth.HealthRules.Assessment;
import com.bjjeire.api.memberhealth.HealthRules.Person;
import com.bjjeire.api.memberhealth.HealthRules.Signals;
import java.time.LocalDate;
import java.util.Arrays;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * The member health rules (spec 010 slice S12, research R4). Weeks are counted back from today: week 0 is the last 7
 * days.
 */
class HealthRulesTest {
    private static final LocalDate TODAY = LocalDate.parse("2026-05-31");
    private static final Person ADULT = new Person(LocalDate.parse("1990-01-01"), false, false, false);

    @Test
    @Tag("#9320")
    void shouldLabelAMemberWhoseAttendanceFellToUnderHalfTheirUsualDrifting() {
        // Three a week for eight weeks, then none for four: usual 2.0 over 12 weeks, 0.0 lately.
        Assessment assessment = HealthRules.assess(ADULT, signals(weeks(0, 0, 0, 0, 3, 3, 3, 3, 3, 3, 3, 3)), TODAY);

        assertThat(assessment.label()).isEqualTo(HealthRules.DRIFTING);
        assertThat(assessment.reasons()).containsExactly(new HealthRules.Reason(HealthRules.ATTENDANCE_DOWN, 0.0, 2.0));
    }

    @Test
    @Tag("#9320")
    void shouldLabelTwoRiskSignalsDriftingEvenWithUsualAttendance() {
        Signals signals =
                new Signals(weeks(2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2), 12, 2, 1, false, null, null, false, 60);

        Assessment assessment = HealthRules.assess(ADULT, signals, TODAY);

        assertThat(assessment.label()).isEqualTo(HealthRules.DRIFTING);
        assertThat(assessment.reasons())
                .extracting(HealthRules.Reason::code)
                .containsExactly(HealthRules.MISSED_BOOKINGS, HealthRules.FAILED_PAYMENTS);
        assertThat(assessment.reasons().getFirst().value()).isEqualTo(2.0);
    }

    @Test
    @Tag("#9320")
    void shouldCountAFreezeAndALongWaitSincePromotionAsRiskSignals() {
        // 30 weeks since a promotion where the organisation's usual gap is 12: more than twice the usual.
        Signals signals = new Signals(weeks(2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2), 12, 0, 0, true, 30, 12, false, 60);

        Assessment assessment = HealthRules.assess(ADULT, signals, TODAY);

        assertThat(assessment.label()).isEqualTo(HealthRules.DRIFTING);
        assertThat(assessment.reasons())
                .containsExactly(
                        new HealthRules.Reason(HealthRules.FROZEN, null, null),
                        new HealthRules.Reason(HealthRules.NO_RECENT_PROMOTION, 30.0, 12.0));
    }

    @Test
    @Tag("#9320")
    void shouldLabelSteadyAttendanceAtOrAboveUsualWithAPositiveSignalThriving() {
        // Four a week for twelve weeks and ready for the next stripe.
        Signals signals = new Signals(weeks(4, 4, 4, 4, 4, 4, 4, 4, 4, 4, 4, 4), 12, 0, 0, false, 10, 12, true, 20);

        Assessment assessment = HealthRules.assess(ADULT, signals, TODAY);

        assertThat(assessment.label()).isEqualTo(HealthRules.THRIVING);
        assertThat(assessment.reasons())
                .containsExactly(
                        new HealthRules.Reason(HealthRules.ATTENDANCE_UP, 4.0, 4.0),
                        new HealthRules.Reason(HealthRules.PROMOTION_READY, null, null),
                        new HealthRules.Reason(HealthRules.STREAK, 8.0, null));
    }

    @Test
    @Tag("#9320")
    void shouldCountTwoYearsAsAMemberAsAPositiveSignal() {
        // Up from two a week to three; a week off in week 5 breaks the streak, so tenure alone makes them thriving.
        Signals signals =
                new Signals(weeks(3, 3, 3, 3, 3, 0, 3, 3, 2, 2, 2, 2), 12, 0, 0, false, null, null, false, 110);

        Assessment assessment = HealthRules.assess(ADULT, signals, TODAY);

        assertThat(assessment.label()).isEqualTo(HealthRules.THRIVING);
        assertThat(assessment.reasons())
                .extracting(HealthRules.Reason::code)
                .containsExactly(HealthRules.ATTENDANCE_UP, HealthRules.LONG_TENURE);
    }

    @Test
    @Tag("#9320")
    void shouldLabelEveryoneElseSteadyWithTheirAttendanceAsTheReason() {
        // At their usual and on a streak, but a risk signal keeps them from thriving. One risk signal alone: not
        // drifting.
        Signals signals =
                new Signals(weeks(2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2), 12, 2, 0, false, null, null, false, 30);

        Assessment assessment = HealthRules.assess(ADULT, signals, TODAY);

        assertThat(assessment.label()).isEqualTo(HealthRules.STEADY);
        assertThat(assessment.reasons())
                .containsExactly(
                        new HealthRules.Reason(HealthRules.ATTENDANCE_USUAL, 2.0, 2.0),
                        new HealthRules.Reason(HealthRules.MISSED_BOOKINGS, 2.0, null));
    }

    @Test
    @Tag("#9320")
    void shouldNotCompareAttendanceForAMemberOfUnderFourWeeks() {
        Signals signals = new Signals(weeks(0, 0, 0), 3, 0, 0, false, null, null, false, 3);

        Assessment assessment = HealthRules.assess(ADULT, signals, TODAY);

        assertThat(assessment.label()).isEqualTo(HealthRules.STEADY);
        assertThat(assessment.reasons()).isEmpty();
    }

    @Test
    @Tag("#9320")
    void shouldReadTheUsualOverTheWeeksSinceJoiningWhenUnderTwelve() {
        // Joined six weeks ago: two a week for two weeks, then one: usual (2+2+1*4)/6, lately 1.0. Not under half.
        Signals signals = new Signals(weeks(1, 1, 1, 1, 2, 2), 6, 0, 0, false, null, null, false, 6);

        Assessment assessment = HealthRules.assess(ADULT, signals, TODAY);

        assertThat(assessment.label()).isEqualTo(HealthRules.STEADY);
        assertThat(assessment.reasons()).containsExactly(new HealthRules.Reason(HealthRules.ATTENDANCE_DOWN, 1.0, 1.3));
    }

    @Test
    @Tag("#9322")
    void shouldLeaveOutAMemberUnderEighteenBeforeScoring() {
        Person sixteen = new Person(TODAY.minusYears(16), false, false, false);
        Person turnsEighteenTomorrow = new Person(TODAY.minusYears(18).plusDays(1), false, false, false);
        Person eighteenToday = new Person(TODAY.minusYears(18), false, false, false);

        // Signals that would label anyone drifting.
        Signals falling = signals(weeks(0, 0, 0, 0, 3, 3, 3, 3, 3, 3, 3, 3));
        assertThat(HealthRules.assess(sixteen, falling, TODAY).excluded()).isTrue();
        assertThat(HealthRules.assess(sixteen, falling, TODAY).label()).isNull();
        assertThat(HealthRules.assess(sixteen, falling, TODAY).reasons()).isEmpty();
        assertThat(HealthRules.assess(turnsEighteenTomorrow, falling, TODAY).excluded())
                .isTrue();
        assertThat(HealthRules.assess(eighteenToday, falling, TODAY).label()).isEqualTo(HealthRules.DRIFTING);
    }

    @Test
    @Tag("#9322")
    void shouldTreatAMemberWithNoDateOfBirthAsAChildUnlessTheyPayForThemselves() {
        Person withGuardians = new Person(null, true, false, false);
        // Joined online by a parent with their own email and no date of birth.
        Person paidForBySomeoneElse = new Person(null, false, true, false);
        Person paysForThemselves = new Person(null, false, false, false);
        Person adultPaidForBySomeoneElse = new Person(LocalDate.parse("1990-01-01"), false, true, false);
        Signals falling = signals(weeks(0, 0, 0, 0, 3, 3, 3, 3, 3, 3, 3, 3));

        assertThat(HealthRules.assess(withGuardians, falling, TODAY).excluded()).isTrue();
        assertThat(HealthRules.assess(paidForBySomeoneElse, falling, TODAY).excluded())
                .isTrue();
        assertThat(HealthRules.assess(paysForThemselves, falling, TODAY).label())
                .isEqualTo(HealthRules.DRIFTING);
        assertThat(HealthRules.assess(adultPaidForBySomeoneElse, falling, TODAY).label())
                .isEqualTo(HealthRules.DRIFTING);
    }

    @Test
    @Tag("#9324")
    void shouldLeaveOutAnOptedOutMemberWithNoLabelOrReasons() {
        Person optedOut = new Person(LocalDate.parse("1990-01-01"), false, false, true);

        Assessment assessment = HealthRules.assess(optedOut, signals(weeks(0, 0, 0, 0, 3, 3, 3, 3, 3, 3, 3, 3)), TODAY);

        assertThat(assessment.optedOut()).isTrue();
        assertThat(assessment.excluded()).isFalse();
        assertThat(assessment.label()).isNull();
        assertThat(assessment.reasons()).isEmpty();
    }

    private static Signals signals(int[] weeks) {
        return new Signals(weeks, weeks.length, 0, 0, false, null, null, false, 60);
    }

    private static int[] weeks(int... checkIns) {
        return Arrays.copyOf(checkIns, checkIns.length);
    }
}
