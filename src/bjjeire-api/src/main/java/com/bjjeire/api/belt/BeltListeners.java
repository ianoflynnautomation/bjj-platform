package com.bjjeire.api.belt;

import com.bjjeire.api.attendance.Attendance;
import com.bjjeire.api.attendance.AttendanceRecorded;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Keeps the stored readiness current when attendance is recorded, and acknowledges a promotion. Both run again safely:
 * readiness is recomputed, never counted up. Neither awards anything (umbrella FR-081).
 */
@Component
@Profile("!seeder")
@Slf4j
class BeltListeners {
    private final MongoTemplate mongoTemplate;
    private final BeltService belts;

    BeltListeners(MongoTemplate mongoTemplate, BeltService belts) {
        this.mongoTemplate = mongoTemplate;
        this.belts = belts;
    }

    /** @param event the attendance row that was stored */
    @ApplicationModuleListener
    public void onAttendanceRecorded(AttendanceRecorded event) {
        Attendance attendance = mongoTemplate.findById(event.attendanceId(), Attendance.class);
        if (attendance != null) {
            belts.refreshReadiness(attendance.getMemberId());
        }
    }

    /** @param event the promotion that was stored. The members' app will notify from here (slice S8). */
    @ApplicationModuleListener
    public void onPromotionRecorded(PromotionRecorded event) {
        log.debug("Promotion {} recorded", event.promotionId());
    }
}
