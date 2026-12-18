package com.bjjeire.api.booking;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;

/**
 * The owner's rule for a late cancellation or a no-show (#9242). Pure: no clock, no store.
 *
 * <p>A class-pack credit is taken at booking. Under {@code useCredit} a late cancel or no-show keeps it used, as if the
 * member attended; under {@code none} and {@code fee} it is given back, and {@code fee} also charges the late fee.
 */
final class LateRules {
    private LateRules() {}

    /**
     * @param state the booking's next state
     * @param keepCredit whether a class-pack credit taken at booking stays used, as if attended
     * @param fee minor units to charge; zero for none
     */
    record Outcome(String state, boolean keepCredit, int fee) {}

    /** @return what a cancellation at {@code now} does; the window's first moment is already late */
    static Outcome forCancel(BookingRules rules, Instant sessionStart, Instant now) {
        Instant windowOpens = sessionStart.minus(Duration.ofHours(rules.getCancelWindowHours()));
        if (now.isBefore(windowOpens)) {
            return new Outcome(Booking.CANCELLED, false, 0);
        }
        return late(rules, Booking.LATE_CANCELLED);
    }

    /** @return what a no-show does */
    static Outcome forNoShow(BookingRules rules) {
        return late(rules, Booking.NO_SHOW);
    }

    /** @return the sentence a member is shown when booking */
    static String describe(BookingRules rules, String currency) {
        String window = "Cancel at least " + rules.getCancelWindowHours() + " hours before class.";
        return switch (rules.getLateRule()) {
            case BookingRules.USE_CREDIT -> window + " A later cancellation or a no-show uses a class from your pack.";
            case BookingRules.FEE ->
                window + " A later cancellation or a no-show costs " + money(rules.getLateFee(), currency) + ".";
            default -> window;
        };
    }

    private static Outcome late(BookingRules rules, String state) {
        return switch (rules.getLateRule()) {
            case BookingRules.USE_CREDIT -> new Outcome(state, true, 0);
            case BookingRules.FEE -> new Outcome(state, false, Math.max(0, rules.getLateFee()));
            default -> new Outcome(state, false, 0);
        };
    }

    /** {@code EUR 7.50}: the code, then the amount in major units. */
    static String money(int minorUnits, String currency) {
        return currency + " " + BigDecimal.valueOf(minorUnits, 2).toPlainString();
    }
}
