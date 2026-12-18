package com.bjjeire.api.booking;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** The owner's rule for a late cancellation or a no-show ({@code #9242}): nothing, a class-pack credit, or a fee. */
class LateRulesTest {
    private static final Instant STARTS = Instant.parse("2026-06-01T18:00:00Z");

    @Test
    @Tag("#9242")
    void shouldCancelWithoutConsequenceBeforeTheWindow() {
        LateRules.Outcome outcome =
                LateRules.forCancel(rules(BookingRules.FEE, 500), STARTS, STARTS.minus(Duration.ofHours(13)));

        assertThat(outcome.state()).isEqualTo(Booking.CANCELLED);
        assertThat(outcome.keepCredit()).isFalse();
        assertThat(outcome.fee()).isZero();
    }

    @Test
    @Tag("#9242")
    void shouldTreatTheWindowsFirstMomentAsLate() {
        LateRules.Outcome outcome =
                LateRules.forCancel(rules(BookingRules.NONE, 0), STARTS, STARTS.minus(Duration.ofHours(12)));

        assertThat(outcome.state()).isEqualTo(Booking.LATE_CANCELLED);
    }

    @Test
    @Tag("#9242")
    void shouldGiveTheCreditBackUnderTheNoneRule() {
        LateRules.Outcome late =
                LateRules.forCancel(rules(BookingRules.NONE, 500), STARTS, STARTS.minus(Duration.ofHours(1)));
        LateRules.Outcome noShow = LateRules.forNoShow(rules(BookingRules.NONE, 500));

        assertThat(late.state()).isEqualTo(Booking.LATE_CANCELLED);
        assertThat(late.keepCredit()).isFalse();
        assertThat(late.fee()).isZero();
        assertThat(noShow.state()).isEqualTo(Booking.NO_SHOW);
        assertThat(noShow.keepCredit()).isFalse();
        assertThat(noShow.fee()).isZero();
    }

    @Test
    @Tag("#9242")
    void shouldCountTheClassAsAttendedUnderTheCreditRule() {
        LateRules.Outcome late =
                LateRules.forCancel(rules(BookingRules.USE_CREDIT, 500), STARTS, STARTS.minus(Duration.ofHours(1)));
        LateRules.Outcome noShow = LateRules.forNoShow(rules(BookingRules.USE_CREDIT, 500));

        assertThat(late.keepCredit()).isTrue();
        assertThat(late.fee()).isZero();
        assertThat(noShow.keepCredit()).isTrue();
        assertThat(noShow.fee()).isZero();
    }

    @Test
    @Tag("#9242")
    void shouldChargeTheFeeAndGiveTheCreditBackUnderTheFeeRule() {
        LateRules.Outcome late =
                LateRules.forCancel(rules(BookingRules.FEE, 750), STARTS, STARTS.minus(Duration.ofMinutes(5)));
        LateRules.Outcome noShow = LateRules.forNoShow(rules(BookingRules.FEE, 750));

        assertThat(late.fee()).isEqualTo(750);
        assertThat(late.keepCredit()).isFalse();
        assertThat(noShow.state()).isEqualTo(Booking.NO_SHOW);
        assertThat(noShow.fee()).isEqualTo(750);
    }

    @Test
    @Tag("#9242")
    void shouldDescribeTheRuleTheMemberIsShownWhenBooking() {
        assertThat(LateRules.describe(rules(BookingRules.NONE, 0), "EUR"))
                .isEqualTo("Cancel at least 12 hours before class.");
        assertThat(LateRules.describe(rules(BookingRules.USE_CREDIT, 0), "EUR"))
                .isEqualTo("Cancel at least 12 hours before class. A later cancellation or a no-show uses a class"
                        + " from your pack.");
        assertThat(LateRules.describe(rules(BookingRules.FEE, 750), "EUR"))
                .isEqualTo("Cancel at least 12 hours before class. A later cancellation or a no-show costs EUR 7.50.");
    }

    private static BookingRules rules(String lateRule, int lateFee) {
        BookingRules rules = BookingRules.defaults("loc");
        rules.setLateRule(lateRule);
        rules.setLateFee(lateFee);
        return rules;
    }
}
