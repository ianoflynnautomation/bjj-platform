package com.bjjeire.api.timetable;

import java.time.Instant;
import java.util.List;

/** A session as the API returns it. */
public record ClassSessionDto(
        String id,
        String classId,
        String locationId,
        Instant startsAt,
        Instant endsAt,
        List<String> coachIds,
        Integer capacity,
        int booked,
        String state,
        Long version) {}
