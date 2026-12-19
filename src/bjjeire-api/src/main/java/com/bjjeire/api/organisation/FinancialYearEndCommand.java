package com.bjjeire.api.organisation;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * What an owner sends to set the financial year end (spec 010 slice S11).
 *
 * @param month 1 to 12
 * @param day a day that month has in every year
 * @param version the organisation settings' version from the last read
 */
public record FinancialYearEndCommand(
        @NotNull @Min(1) @Max(12) Integer month,
        @NotNull @Min(1) @Max(31) Integer day,
        @NotNull Long version) {}
