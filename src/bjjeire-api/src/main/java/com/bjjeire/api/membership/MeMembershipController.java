package com.bjjeire.api.membership;

import com.bjjeire.api.account.AccountIdentity;
import com.bjjeire.api.common.AiTool;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.member.MemberDto;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** The signed-in account's membership and family. An unlinked account gets an empty list. */
@RestController
@SecurityRequirement(name = "BearerAuth")
public class MeMembershipController {
    private final MembershipService memberships;

    /** @param memberships memberships */
    public MeMembershipController(MembershipService memberships) {
        this.memberships = memberships;
    }

    /** @param jwt the account token @return that person's memberships */
    @GetMapping(ApiRoutes.ME_MEMBERSHIP)
    @AiTool(kind = "read", summary = "Read the signed-in account's memberships")
    public List<MembershipDto> membership(@AuthenticationPrincipal Jwt jwt) {
        return memberships.mine(AccountIdentity.from(jwt).subject());
    }

    /** @param jwt the account token @return the family they pay for or guard */
    @GetMapping(ApiRoutes.ME_FAMILY)
    @AiTool(kind = "read", summary = "Read the signed-in account's family")
    public List<MemberDto> family(@AuthenticationPrincipal Jwt jwt) {
        return memberships.family(AccountIdentity.from(jwt).subject());
    }
}
