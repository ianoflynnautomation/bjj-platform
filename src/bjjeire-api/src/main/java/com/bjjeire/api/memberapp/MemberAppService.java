package com.bjjeire.api.memberapp;

import com.bjjeire.api.memberapp.MemberAppDtos.AthleteOrganisationsDto;
import com.bjjeire.api.memberapp.MemberAppDtos.KindsCommand;
import com.bjjeire.api.memberapp.MemberAppDtos.KindsDto;
import com.bjjeire.api.memberapp.MemberAppDtos.PushSubscriptionDto;
import com.bjjeire.api.memberapp.MemberAppDtos.SubscribeCommand;
import java.util.List;

/** Push subscriptions, email kinds, and the organisations an athlete can open. */
public interface MemberAppService {
    /** @return the new subscription @param athleteId the token subject */
    PushSubscriptionDto subscribe(String athleteId, SubscribeCommand command);

    /** @return this member's phones */
    List<PushSubscriptionDto> subscriptions(String athleteId);

    /** @return the subscription after the kinds change */
    PushSubscriptionDto kinds(String athleteId, String subscriptionId, KindsCommand command);

    /** Removes one of this member's phones. Missing, or someone else's, is 404. */
    void unsubscribe(String athleteId, String subscriptionId);

    /** @return the email kinds, all on when the member has never set them */
    KindsDto notificationKinds(String athleteId);

    /** @return the email kinds as stored */
    KindsDto setNotificationKinds(String athleteId, KindsCommand command);

    /** @return this organisation plus any the control plane names for the same athlete */
    AthleteOrganisationsDto organisations(String athleteId);
}
