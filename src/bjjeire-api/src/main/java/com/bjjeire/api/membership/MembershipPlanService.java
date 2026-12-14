package com.bjjeire.api.membership;

import com.bjjeire.api.common.PagedResponse;
import com.bjjeire.api.common.PaginationRequest;

/** Plans staff sell, and the public list of active ones. */
public interface MembershipPlanService {
    /** @return the stored plan */
    MembershipPlanDto create(SaveMembershipPlanCommand command);

    /** @return the replaced plan */
    MembershipPlanDto update(String id, SaveMembershipPlanCommand command);

    /** @return one plan */
    MembershipPlanDto get(String id);

    /** @return plans the caller may manage */
    PagedResponse<MembershipPlanDto> adminList(PaginationRequest page);

    /** @return active plans, optionally at one location. Cached */
    PagedResponse<MembershipPlanDto> publicList(PaginationRequest page, String locationId);
}
