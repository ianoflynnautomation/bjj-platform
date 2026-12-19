package com.bjjeire.api.report;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * What an owner or a manager sends to save a scheduled report.
 *
 * @param name what the recipients see in the subject
 * @param report {@code revenue}, {@code retention} or {@code attendance}
 * @param dimension revenue only: {@code plan}, {@code location}, {@code item} or {@code method}; default location
 * @param locationIds none means every location each recipient works at
 * @param recipientStaffIds active staff with an email address
 * @param cadence {@code weekly} or {@code monthly}
 * @param day weekly: 1 Monday to 7 Sunday; monthly: 1 to 28
 */
public record ReportScheduleCommand(
        @NotBlank @Size(max = 80) String name,
        @NotBlank String report,
        String dimension,
        List<String> locationIds,
        @NotEmpty @Size(max = 20) List<String> recipientStaffIds,
        @NotBlank String cadence,
        @NotNull @Min(1) @Max(28) Integer day) {}
