package com.bjjeire.api.timetable;

import java.util.List;

/** A class as the API returns it. */
public record TimetableClassDto(
        String id,
        String locationId,
        String name,
        String discipline,
        List<String> coachIds,
        int weekday,
        String startsAt,
        int durationMinutes,
        Integer capacity,
        String booking,
        boolean active,
        Long version,
        Integer usualSize) {}
