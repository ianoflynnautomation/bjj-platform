package com.bjjeire.api.memberhealth;

import com.bjjeire.api.memberhealth.MemberInsightsDtos.MemberHealthDto;
import com.bjjeire.api.memberhealth.MemberInsightsDtos.MemberInsightsDto;
import com.bjjeire.api.memberhealth.MemberInsightsDtos.MemberInsightsLookBackDto;

/** Members' health labels for staff with {@code INSIGHTS_VIEW}, at the locations they work at (spec 010 slice S12). */
public interface MemberInsightsService {
    /**
     * @param locationId one location, or every open location the caller works at when null
     * @param label only this label, when given
     * @return the labelled and opted-out members, with counts
     */
    MemberInsightsDto list(String locationId, String label);

    /**
     * @param memberId the member
     * @return their health view, with a drafted message when drifting. 404 for a child or before the first run
     */
    MemberHealthDto member(String memberId);

    /**
     * @param locationId one location, or every open location the caller works at when null
     * @return how many members labelled drifting 90 to 180 days ago cancelled within 90 days
     */
    MemberInsightsLookBackDto lookBack(String locationId);
}
