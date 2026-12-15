package com.bjjeire.api.attendance;

import lombok.extern.slf4j.Slf4j;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/** Acknowledges a recorded attendance. Running twice changes nothing. */
@Component
@Slf4j
class AttendanceRecordedListener {
    /** @param event the attendance row that was stored */
    @ApplicationModuleListener
    public void onAttendanceRecorded(AttendanceRecorded event) {
        log.debug("Attendance {} recorded", event.attendanceId());
    }
}
