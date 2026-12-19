package com.bjjeire.api.member;

import com.bjjeire.api.common.AiTool;
import com.bjjeire.api.common.ApiRoutes;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The signed-in member's own choice about member insights (spec 010 slice S12, #9324). Governed by MemberInsights. */
@RestController
@RequestMapping(ApiRoutes.ME_INSIGHTS_OPT_OUT)
@Profile("!seeder")
public class MeInsightsOptOutController {
    private final MemberService members;

    /** @param members the members */
    public MeInsightsOptOutController(MemberService members) {
        this.members = members;
    }

    /**
     * @param jwt the athlete; the subject is their athlete id
     * @return whether they are left out of member insights
     */
    @GetMapping
    @Operation(
            summary = "Read my member insights choice",
            description = "Whether the signed-in member is left out of the health labels staff see. 404 when they are"
                    + " not a member. Never returns a label.")
    @AiTool(kind = "read", summary = "Show whether the signed-in member is left out of member insights")
    public InsightsOptOutDto get(@AuthenticationPrincipal Jwt jwt) {
        return members.insightsOptOut(jwt.getSubject());
    }

    /**
     * @param jwt the athlete
     * @param command the choice
     * @return the choice as stored
     */
    @PutMapping
    @Operation(
            summary = "Set my member insights choice",
            description = "Opting out leaves the signed-in member out of health labels and drafted messages from the"
                    + " next nightly run; staff then see only that they opted out. Opting back in includes them again"
                    + " from the next run. Setting the same value again changes nothing.")
    @AiTool(kind = "write", confirm = true, summary = "Opt the signed-in member out of, or back into, member insights")
    public InsightsOptOutDto set(@AuthenticationPrincipal Jwt jwt, @RequestBody @Valid InsightsOptOutCommand command) {
        return members.setInsightsOptOut(jwt.getSubject(), command.optOut());
    }
}
