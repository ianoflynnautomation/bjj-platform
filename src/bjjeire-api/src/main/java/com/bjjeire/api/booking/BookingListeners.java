package com.bjjeire.api.booking;

import com.bjjeire.api.attendance.AttendanceRecorded;
import com.bjjeire.api.membership.MembershipChanged;
import com.bjjeire.api.timetable.ClassSessionCancelled;
import java.time.Clock;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Booking's reactions to other features' events (ADR-0017: ids only). Each one moves bookings with conditional updates,
 * so a redelivered event changes nothing.
 */
@Component
class BookingListeners {
    private final BookingSettlement settlement;
    private final Clock clock;

    /** @param settlement what happens to bookings @param clock the test clock */
    BookingListeners(BookingSettlement settlement, Clock clock) {
        this.settlement = settlement;
        this.clock = clock;
    }

    /** A place came free: the first person waiting moves in before the cut-off (#9241). */
    @ApplicationModuleListener
    public void onPlaceFreed(PlaceFreed event) {
        settlement.promote(event.sessionId(), clock.instant());
    }

    /** A class was cancelled: bookings cancelled, credits back, everyone told (FR-045). */
    @ApplicationModuleListener
    public void onClassSessionCancelled(ClassSessionCancelled event) {
        settlement.sessionCancelled(event.sessionId(), clock.instant());
    }

    /** A check-in marks a booking attended. */
    @ApplicationModuleListener
    public void onAttendanceRecorded(AttendanceRecorded event) {
        settlement.attended(event.attendanceId());
    }

    /** A new membership may be a trial visitor joining (#9244). */
    @ApplicationModuleListener
    public void onMembershipChanged(MembershipChanged event) {
        settlement.converted(event.membershipId());
    }
}
