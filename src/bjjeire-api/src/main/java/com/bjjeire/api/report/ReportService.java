package com.bjjeire.api.report;

import com.bjjeire.api.report.ReportDtos.ReportDrilldownDto;
import com.bjjeire.api.report.ReportDtos.ReportDto;
import com.bjjeire.api.report.ReportDtos.ReportScheduleDto;
import java.time.LocalDate;
import java.util.List;

/** Reports, the records behind their figures, export and schedules (spec 010 slice S10), for the current caller. */
public interface ReportService {
    /**
     * @param report {@code revenue}, {@code retention} or {@code attendance}
     * @param locationIds the locations asked for; none means every open location the caller works at
     * @param dimension revenue only; null for {@code location}
     * @return the report. 404 for an unknown report or one whose features are off everywhere in scope
     */
    ReportDto report(String report, LocalDate from, LocalDate to, List<String> locationIds, String dimension);

    /** @return the records behind one report row, read by the same rule */
    ReportDrilldownDto drilldown(
            String metric,
            LocalDate from,
            LocalDate to,
            List<String> locationIds,
            String dimension,
            String key,
            String currency);

    /** @return the caller's schedules: every schedule for an owner, their own for a manager */
    List<ReportScheduleDto> schedules();

    /** @return the saved schedule */
    ReportScheduleDto saveSchedule(ReportScheduleCommand command);

    /** Deletes a schedule the caller can see; 404 otherwise. */
    void deleteSchedule(String id);

    /**
     * Sends every schedule due on {@code today} that has not been sent for its period, each recipient in their own
     * scope.
     *
     * @param today the UTC date
     */
    void sendDue(LocalDate today);
}
