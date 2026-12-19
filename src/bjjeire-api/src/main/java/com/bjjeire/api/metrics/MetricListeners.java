package com.bjjeire.api.metrics;

import com.bjjeire.api.attendance.Attendance;
import com.bjjeire.api.attendance.AttendanceRecorded;
import org.springframework.context.annotation.Profile;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Keeps the daily rollups in step with the records. Each run recounts the day, so running twice changes nothing
 * (ADR-0017); a missed event is healed by {@link MetricRollupSweep}.
 */
@Component
@Profile("!seeder")
class MetricListeners {
    private final MongoTemplate mongoTemplate;
    private final Metrics metrics;

    MetricListeners(MongoTemplate mongoTemplate, Metrics metrics) {
        this.mongoTemplate = mongoTemplate;
        this.metrics = metrics;
    }

    /** @param event the attendance row that was stored */
    @ApplicationModuleListener
    public void onAttendanceRecorded(AttendanceRecorded event) {
        Attendance attendance = mongoTemplate.findById(event.attendanceId(), Attendance.class);
        if (attendance != null && attendance.getSessionDate() != null) {
            metrics.refresh(Metric.CHECK_INS, attendance.getLocationId(), attendance.getSessionDate());
            metrics.refresh(Metric.CHECK_INS_BY_HOUR, attendance.getLocationId(), attendance.getSessionDate());
        }
    }
}
