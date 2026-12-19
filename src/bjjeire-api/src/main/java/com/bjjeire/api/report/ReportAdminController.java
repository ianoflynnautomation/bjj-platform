package com.bjjeire.api.report;

import com.bjjeire.api.common.AiTool;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.ValidObjectId;
import com.bjjeire.api.report.ReportDtos.ReportDrilldownDto;
import com.bjjeire.api.report.ReportDtos.ReportDto;
import com.bjjeire.api.report.ReportDtos.ReportScheduleDto;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Reports on revenue, retention and attendance, the records behind each figure, the spreadsheet export and scheduled
 * emails (spec 010 slice S10). An owner or a manager; revenue also needs {@code MONEY_FIGURES} (FR-089).
 */
@RestController
@RequestMapping(ApiRoutes.REPORT + "/admin")
@Profile("!seeder")
public class ReportAdminController {
    private final ReportService reports;

    /** @param reports the reports */
    public ReportAdminController(ReportService reports) {
        this.reports = reports;
    }

    /**
     * @param report {@code revenue}, {@code retention} or {@code attendance}
     * @param from the first local day
     * @param to the last local day, included; at most 366 days after {@code from}
     * @param locationId repeatable; without it, every open location the caller works at
     * @param dimension revenue: {@code plan}, {@code location} (default), {@code item} or {@code method}
     * @return the report. 404 for an unknown report or one whose features are off everywhere in scope
     */
    @GetMapping("/{report}")
    @AiTool(kind = "read", summary = "Show a revenue, retention or attendance report for a period")
    public ReportDto report(
            @PathVariable String report,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) List<@ValidObjectId String> locationId,
            @RequestParam(required = false) String dimension) {
        return reports.report(report, from, to, locationId, dimension);
    }

    /**
     * The same report as a spreadsheet file: CSV in UTF-8 with a byte-order mark.
     *
     * @return the file, named {@code <report>-<from>-<to>.csv}
     */
    @GetMapping(value = "/{report}/export", produces = "text/csv")
    @AiTool(kind = "read", summary = "Export a report as a spreadsheet file")
    public ResponseEntity<byte[]> export(
            @PathVariable String report,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) List<@ValidObjectId String> locationId,
            @RequestParam(required = false) String dimension) {
        ReportDto built = reports.report(report, from, to, locationId, dimension);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(ReportCsv.CONTENT_TYPE))
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(ReportCsv.filename(built))
                                .build()
                                .toString())
                .body(ReportCsv.write(built));
    }

    /**
     * @param metric a report row's metric
     * @param dimension and {@code key}: the row's part; {@code key} alone for a join month or a check-ins location
     * @param currency revenue: only that currency
     * @return the records behind the row; their count, or for revenue their total, is the row's figure
     */
    @GetMapping("/drilldown")
    @AiTool(kind = "read", summary = "List the records behind a report figure")
    public ReportDrilldownDto drilldown(
            @RequestParam String metric,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) List<@ValidObjectId String> locationId,
            @RequestParam(required = false) String dimension,
            @RequestParam(required = false) String key,
            @RequestParam(required = false) String currency) {
        return reports.drilldown(metric, from, to, locationId, dimension, key, currency);
    }

    /** @return every schedule for an owner; a manager's own */
    @GetMapping("/schedule")
    @AiTool(kind = "read", summary = "List scheduled report emails")
    public List<ReportScheduleDto> schedules() {
        return reports.schedules();
    }

    /**
     * Saves a scheduled report. Creating it again inserts a second schedule.
     *
     * @return 201 with the schedule
     */
    @PostMapping("/schedule")
    @AiTool(kind = "write", confirm = true, summary = "Schedule a report email to staff")
    public ResponseEntity<ReportScheduleDto> saveSchedule(@Valid @RequestBody ReportScheduleCommand command) {
        ReportScheduleDto saved = reports.saveSchedule(command);
        return ResponseEntity.created(URI.create(ApiRoutes.REPORT + "/admin/schedule/" + saved.id()))
                .body(saved);
    }

    /** @param id a schedule the caller can see; a second delete is 404 */
    @DeleteMapping("/schedule/{id}")
    @AiTool(kind = "write", confirm = true, summary = "Stop a scheduled report email")
    public ResponseEntity<Void> deleteSchedule(@PathVariable @ValidObjectId String id) {
        reports.deleteSchedule(id);
        return ResponseEntity.noContent().build();
    }
}
