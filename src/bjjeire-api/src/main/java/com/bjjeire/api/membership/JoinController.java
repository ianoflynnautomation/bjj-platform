package com.bjjeire.api.membership;

import com.bjjeire.api.account.AccountIdentity;
import com.bjjeire.api.common.AiTool;
import com.bjjeire.api.common.ApiRoutes;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * The public join (spec 010 #9211, #9212): a guest or a signed-in athlete. Exists while Billing is on somewhere and is
 * refused where it is off at the location named. Joining again with the same email is 409 and does not replay 201.
 */
@RestController
public class JoinController {
    private final JoinService joins;

    /** @param joins the join flow */
    public JoinController(JoinService joins) {
        this.joins = joins;
    }

    /** @param jwt the account token, when signed in @param command plan, payer, members, waiver @return what joined */
    @PostMapping(ApiRoutes.JOIN)
    @AiTool(kind = "write", confirm = true, summary = "Join a plan online and start saving a payment method")
    public ResponseEntity<JoinResultDto> join(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody JoinCommand command) {
        String athleteId = jwt == null ? null : AccountIdentity.from(jwt).subject();
        JoinResultDto joined = joins.join(command, athleteId);
        return ResponseEntity.status(HttpStatus.CREATED).body(joined);
    }
}
