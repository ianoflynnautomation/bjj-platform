package com.bjjeire.api.attendance;

/** A new attendance row was stored. The id is the whole event (ADR-0017). */
public record AttendanceRecorded(String attendanceId) {}
