package com.bjjeire.api.member;

import lombok.extern.slf4j.Slf4j;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/** Acknowledges an erasure. Later slices react. Running twice changes nothing. */
@Component
@Slf4j
class MemberErasedListener {
    /** @param event the erased member */
    @ApplicationModuleListener
    public void onMemberErased(MemberErased event) {
        log.debug("Member {} erased", event.memberId());
    }
}
