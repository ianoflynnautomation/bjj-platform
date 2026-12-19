package com.bjjeire.api.attendanceanalytics;

import com.bjjeire.api.attendanceanalytics.AttendanceAnalyticsDtos.ClassFillReportDto;
import com.bjjeire.api.attendanceanalytics.AttendanceAnalyticsDtos.PeakHoursDto;
import com.bjjeire.api.common.AiTool;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.ValidObjectId;
import com.bjjeire.api.metrics.MetricMaths;
import java.time.LocalDate;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** When members come and which classes fill (spec 010 slice S10). An owner or a manager, for their locations. */
@RestController
@RequestMapping(ApiRoutes.ATTENDANCE_ANALYTICS + "/admin")
@Profile("!seeder")
public class AttendanceAnalyticsAdminController {
    private final AttendanceAnalyticsService analytics;

    /** @param analytics the analytics */
    public AttendanceAnalyticsAdminController(AttendanceAnalyticsService analytics) {
        this.analytics = analytics;
    }

    /**
     * @param from the first local day
     * @param to the last local day, included; at most 366 days after {@code from}
     * @param locationId repeatable; without it, every open location the caller works at
     * @return check-ins by weekday and hour, and by month, per location
     */
    @GetMapping("/peak-hours")
    @AiTool(kind = "read", summary = "Show when members come, by weekday and hour")
    public PeakHoursDto peakHours(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) List<@ValidObjectId String> locationId) {
        return analytics.peakHours(from, to, locationId);
    }

    /**
     * @param below a class under this average fill, in percent, runs under; default 25
     * @param fills a class at or above this fills; default 80
     * @return each class's average fill against its places, its weekly trend and its status
     */
    @GetMapping("/classes")
    @AiTool(kind = "read", summary = "Show which classes fill and which run under a level")
    public ClassFillReportDto classes(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) List<@ValidObjectId String> locationId,
            @RequestParam(defaultValue = "" + MetricMaths.DEFAULT_BELOW) int below,
            @RequestParam(defaultValue = "" + MetricMaths.DEFAULT_FILLS) int fills) {
        return analytics.classes(from, to, locationId, below, fills);
    }
}
