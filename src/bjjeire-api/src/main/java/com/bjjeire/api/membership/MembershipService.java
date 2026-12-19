package com.bjjeire.api.membership;

import com.bjjeire.api.common.PagedResponse;
import com.bjjeire.api.common.PaginationRequest;
import com.bjjeire.api.member.MemberDto;
import java.util.Collection;
import java.util.List;

/** Memberships, hand payments, and what the signed-in account can see. */
public interface MembershipService {
    /** @return the opened membership. The member becomes active */
    MembershipDto open(OpenMembershipCommand command);

    /**
     * Opens a membership a front-desk sale paid for (spec 010 slice S9): a drop-in, a class pack or a fixed term, paid
     * in full, so nothing is billed and no hand payment is due. Opening the same id twice opens one.
     *
     * @param membershipId the id the sale chose when it was started
     */
    void openSold(String membershipId, String memberId, String planId, String locationId);

    /** @return memberships for one member, inside the locations the caller may see */
    PagedResponse<MembershipDto> list(PaginationRequest page, String memberId, Collection<String> locationIds);

    /** @return the membership after it freezes */
    MembershipDto freeze(String id, long version);

    /** @return the membership after it thaws */
    MembershipDto thaw(String id, long version);

    /** @return the membership on the new plan */
    MembershipDto change(String id, ChangeMembershipCommand command);

    /** @return the membership after cancel */
    MembershipDto cancel(String id, long version);

    /** Records a hand payment. Refused while Billing is on at the join location. */
    ManualPaymentDto recordPayment(String memberId, RecordPaymentCommand command);

    /** @return member ids with a pending payment at the given locations */
    List<String> pendingMemberIds(Collection<String> locationIds);

    /** @return the caller's memberships, or an empty list when they are not linked */
    List<MembershipDto> mine(String athleteId);

    /** @return the caller's family, or an empty list when they are not linked */
    List<MemberDto> family(String athleteId);
}
