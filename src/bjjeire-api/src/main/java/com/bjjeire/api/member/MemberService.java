package com.bjjeire.api.member;

import com.bjjeire.api.common.PagedResponse;
import com.bjjeire.api.common.PaginationRequest;
import java.util.Collection;
import java.util.List;

/** Members, payers and erasure. */
public interface MemberService {
    /** @return the member after it is stored. A plan is opened by the caller, not here */
    MemberDto create(SaveMemberCommand command);

    /** @return the member after the replacement */
    MemberDto update(String id, SaveMemberCommand command);

    /** @return one member, including an erased shell */
    MemberDto get(String id);

    /**
     * @param onlyIds when non-null, only these ids. An empty collection is an empty page
     * @return a page of members who are not deleted
     */
    PagedResponse<MemberDto> list(PaginationRequest page, Collection<String> locationIds, List<String> onlyIds);

    /** Blanks personal fields and keeps the id. */
    MemberDto erase(String id);

    /** @return the payer after it is stored */
    PayerDto savePayer(SavePayerCommand command);

    /**
     * @param locationIds locations the caller can reach
     * @return payers linked to a non-deleted member at one of those locations
     */
    List<PayerDto> payers(Collection<String> locationIds);
}
