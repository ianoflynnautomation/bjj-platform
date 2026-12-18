package com.bjjeire.api.billing;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * When a failed charge is tried again (ADR-0033, research Deferred). The days count from the due date; once they run
 * out the invoice is past due.
 */
public final class RetrySchedule {
    /** The default: days 1, 3, 5 and 7 after the due date. */
    public static final List<Integer> DEFAULT_DAYS = List.of(1, 3, 5, 7);

    static final int MAX_RETRIES = 10;
    static final int MAX_DAY = 30;

    private RetrySchedule() {}

    /**
     * @param dueOn the invoice's due date
     * @param failedAttempts attempts that have failed so far, the first included
     * @param retryDays the owner's days, rising
     * @return the day of the next attempt, or empty when the invoice is now past due
     */
    public static Optional<LocalDate> nextAttempt(LocalDate dueOn, int failedAttempts, List<Integer> retryDays) {
        int index = failedAttempts - 1;
        if (index < 0 || index >= retryDays.size()) {
            return Optional.empty();
        }
        return Optional.of(dueOn.plusDays(retryDays.get(index)));
    }

    /** @return whether {@code days} is at most ten rising days between 1 and 30 */
    public static boolean valid(List<Integer> days) {
        if (days == null || days.size() > MAX_RETRIES) {
            return false;
        }
        int previous = 0;
        for (Integer day : days) {
            if (day == null || day <= previous || day > MAX_DAY) {
                return false;
            }
            previous = day;
        }
        return true;
    }
}
