package com.bjjeire.api.timetable;

import lombok.extern.slf4j.Slf4j;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/** Acknowledges a cancelled session. Booking reacts in a later slice. Running twice changes nothing. */
@Component
@Slf4j
class ClassSessionCancelledListener {
    /** @param event the cancelled session */
    @ApplicationModuleListener
    public void onClassSessionCancelled(ClassSessionCancelled event) {
        log.debug("Session {} cancelled", event.sessionId());
    }
}
