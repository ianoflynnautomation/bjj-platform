package com.bjjeire.api.attendanceanalytics;

import java.time.LocalDate;
import java.util.List;

/** Attendance analytics' wire shape (spec 010 slice S10). Absent fields are left out of the JSON. */
public final class AttendanceAnalyticsDtos {
    private AttendanceAnalyticsDtos() {}

    /**
     * @param from the first local day
     * @param to the last local day, included
     * @param locations one per location in scope where Attendance is on
     */
    public record PeakHoursDto(LocalDate from, LocalDate to, List<LocationPeakHoursDto> locations) {}

    /**
     * @param locationId the location
     * @param name its name
     * @param cells check-ins by weekday and hour; a cell with none is absent
     * @param months check-ins in each month of the period, oldest first, zero where none
     * @param busiest the cell with the most check-ins, the earliest on a tie; absent with none
     */
    public record LocationPeakHoursDto(
            String locationId,
            String name,
            List<PeakHourCellDto> cells,
            List<MonthTotalDto> months,
            PeakHourCellDto busiest) {}

    /**
     * @param weekday ISO weekday, 1 Monday to 7 Sunday
     * @param hour 0 to 23, local time of the check-in
     * @param value check-ins
     */
    public record PeakHourCellDto(int weekday, int hour, long value) {}

    /**
     * @param month {@code yyyy-MM}
     * @param value check-ins
     */
    public record MonthTotalDto(String month, long value) {}

    /**
     * @param below a class under this average fill, in percent, runs under
     * @param fills a class at or above this average fill fills
     * @param classes every class with a session in the period at the locations in scope where Attendance is on
     */
    public record ClassFillReportDto(LocalDate from, LocalDate to, int below, int fills, List<ClassFillDto> classes) {}

    /**
     * @param classId the class
     * @param name its name
     * @param locationId where it runs
     * @param sessions sessions in the period that started and were not cancelled
     * @param checkIns their check-ins
     * @param basis what fill is measured against: {@code capacity} or {@code usualSize}; absent with neither
     * @param averageFill the average of the sessions' fills, a whole percentage rounded down; absent with no basis
     * @param status {@code fills}, {@code under} or {@code between}; absent with no basis
     * @param trend the average fill of each ISO week, oldest first; empty with no basis
     */
    public record ClassFillDto(
            String classId,
            String name,
            String locationId,
            int sessions,
            long checkIns,
            String basis,
            Integer averageFill,
            String status,
            List<WeekFillDto> trend) {}

    /**
     * @param weekStart the week's Monday
     * @param fill that week's average fill, a whole percentage rounded down
     */
    public record WeekFillDto(LocalDate weekStart, int fill) {}
}
