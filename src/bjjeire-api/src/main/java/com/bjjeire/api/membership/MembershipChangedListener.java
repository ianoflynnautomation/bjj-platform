package com.bjjeire.api.membership;

import lombok.extern.slf4j.Slf4j;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/** Acknowledges a membership change. Running twice changes nothing. */
@Component
@Slf4j
class MembershipChangedListener {
    /** @param event the membership that changed */
    @ApplicationModuleListener
    public void onMembershipChanged(MembershipChanged event) {
        log.debug("Membership {} changed", event.membershipId());
    }
}
