package com.bjjeire.api.metrics;

import java.time.YearMonth;

/**
 * Check-ins in one month at one local weekday and hour, from the {@code checkInsByHour} rollups (spec 010 slice S10).
 *
 * @param month the month
 * @param weekday ISO weekday, 1 Monday to 7 Sunday
 * @param hour 0 to 23, local time
 * @param value the check-ins
 */
public record HourCell(YearMonth month, int weekday, int hour, long value) {}
