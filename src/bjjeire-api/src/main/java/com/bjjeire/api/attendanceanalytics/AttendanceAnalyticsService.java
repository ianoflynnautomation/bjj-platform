package com.bjjeire.api.attendanceanalytics;

import com.bjjeire.api.attendanceanalytics.AttendanceAnalyticsDtos.ClassFillReportDto;
import com.bjjeire.api.attendanceanalytics.AttendanceAnalyticsDtos.PeakHoursDto;
import java.time.LocalDate;
import java.util.List;

/** Peak hours and class fill (spec 010 slice S10), for the current caller's locations. */
public interface AttendanceAnalyticsService {
    /**
     * @return check-ins by weekday and hour, and by month, per location. 404 with Attendance off everywhere in scope
     */
    PeakHoursDto peakHours(LocalDate from, LocalDate to, List<String> locationIds);

    /**
     * @param below a class under this average fill runs under; 1 to 100
     * @param fills a class at or above this fills; above {@code below}, at most 100
     * @return each class's average fill, trend and status
     */
    ClassFillReportDto classes(LocalDate from, LocalDate to, List<String> locationIds, int below, int fills);
}
