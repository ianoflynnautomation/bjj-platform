package com.bjjeire.api.timetable;

import com.bjjeire.api.common.ValidObjectId;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.List;

/**
 * What staff send to add or replace a weekly class. {@code usualSize} is how many usually come to a class with no
 * capacity (slice S10); optional.
 */
public record SaveClassCommand(
        @NotBlank String name,
        @NotBlank @ValidObjectId String locationId,
        @NotBlank String discipline,
        List<String> coachIds,
        @NotNull Integer weekday,
        @NotBlank String startsAt,
        @NotNull @Positive Integer durationMinutes,
        Integer capacity,
        @NotBlank String booking,
        @NotNull Boolean active,
        Long version,
        @Min(1) @Max(500) Integer usualSize) {}
