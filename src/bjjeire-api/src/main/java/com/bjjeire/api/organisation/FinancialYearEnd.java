package com.bjjeire.api.organisation;

import java.time.LocalDate;
import java.time.MonthDay;

/**
 * The last day of the organisation's financial year (spec 010 slice S11). The revenue forecast runs to it. An
 * organisation that has not set one ends its year on 31 December.
 *
 * @param month 1 to 12
 * @param day a day that month has in every year: 29 February is refused
 */
public record FinancialYearEnd(int month, int day) {
    /** The year end of an organisation that has not set one. */
    public static final FinancialYearEnd DEFAULT = new FinancialYearEnd(12, 31);

    /** @return whether the month and day name a day every year has */
    public static boolean valid(int month, int day) {
        if (month < 1 || month > 12 || day < 1) {
            return false;
        }
        return day <= (month == 2 ? 28 : java.time.Month.of(month).maxLength());
    }

    /** @return the first year end on or after {@code today} */
    public LocalDate onOrAfter(LocalDate today) {
        LocalDate end = MonthDay.of(month, day).atYear(today.getYear());
        return end.isBefore(today) ? end.plusYears(1) : end;
    }
}
