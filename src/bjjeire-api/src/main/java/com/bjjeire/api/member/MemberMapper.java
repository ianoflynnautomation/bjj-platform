package com.bjjeire.api.member;

import com.bjjeire.api.common.StaffAccess;
import java.util.List;

/** Maps a stored member onto the API shape, blanking contact details the role may not see. */
public final class MemberMapper {
    private MemberMapper() {}

    /** @return the member the caller is allowed to see */
    public static MemberDto toDto(Member member) {
        boolean personal =
                StaffAccess.current().map(StaffAccess::seesPersonalDetails).orElse(true);
        List<String> guardians = member.getGuardianIds() == null ? List.of() : List.copyOf(member.getGuardianIds());
        return new MemberDto(
                member.getId(),
                member.getName(),
                personal ? member.getEmail() : null,
                personal ? member.getPhone() : null,
                personal ? member.getDateOfBirth() : null,
                member.getHomeLocationId(),
                member.getPayerId(),
                guardians,
                member.getWaiver(),
                member.getAthleteId(),
                member.getState(),
                member.getVersion());
    }

    /** @return the payer */
    public static PayerDto toDto(Payer payer) {
        List<String> memberIds = payer.getMemberIds() == null ? List.of() : List.copyOf(payer.getMemberIds());
        boolean personal =
                StaffAccess.current().map(StaffAccess::seesPersonalDetails).orElse(true);
        return new PayerDto(
                payer.getId(),
                payer.getMemberId(),
                payer.getName(),
                personal ? payer.getEmail() : null,
                memberIds,
                payer.getVersion());
    }
}
