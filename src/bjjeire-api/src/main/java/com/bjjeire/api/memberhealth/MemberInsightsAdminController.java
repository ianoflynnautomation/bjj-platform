package com.bjjeire.api.memberhealth;

import com.bjjeire.api.common.AiTool;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.ValidObjectId;
import com.bjjeire.api.memberhealth.MemberInsightsDtos.MemberHealthDto;
import com.bjjeire.api.memberhealth.MemberInsightsDtos.MemberInsightsDto;
import com.bjjeire.api.memberhealth.MemberInsightsDtos.MemberInsightsLookBackDto;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.constraints.Pattern;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Who is thriving and who is drifting (spec 010 slice S12). An owner, a manager or a coach, for their locations. */
@RestController
@RequestMapping(ApiRoutes.MEMBER_INSIGHTS + "/admin")
@Profile("!seeder")
public class MemberInsightsAdminController {
    private final MemberInsightsService insights;

    /** @param insights member insights */
    public MemberInsightsAdminController(MemberInsightsService insights) {
        this.insights = insights;
    }

    /**
     * @param locationId one location; without it, every open location the caller works at
     * @param label only members with this label
     * @return the labelled and opted-out members, with counts
     */
    @GetMapping
    @Operation(
            summary = "List members' health labels",
            description = "Each adult member at the caller's locations, labelled thriving, steady or drifting by the"
                    + " last nightly run, with the reasons. Members under 18 are never labelled. A member who opted"
                    + " out shows only that.")
    @AiTool(kind = "read", summary = "List members labelled thriving, steady or drifting, with the reasons")
    public MemberInsightsDto list(
            @RequestParam(required = false) @ValidObjectId String locationId,
            @RequestParam(required = false) @Pattern(regexp = "thriving|steady|drifting") String label) {
        return insights.list(locationId, label);
    }

    /**
     * @param memberId the member
     * @return their health view
     */
    @GetMapping("/member/{memberId}")
    @Operation(
            summary = "Read one member's health view",
            description = "The label, its reasons and how it changed over 26 weeks. For a drifting member, a drafted"
                    + " message staff may send themselves: nothing is sent from here.")
    @AiTool(kind = "read", summary = "Show one member's health label, reasons and drafted message")
    public MemberHealthDto member(@PathVariable @ValidObjectId String memberId) {
        return insights.member(memberId);
    }

    /**
     * @param locationId one location; without it, every open location the caller works at
     * @return the look-back
     */
    @GetMapping("/look-back")
    @Operation(
            summary = "Look back at members labelled drifting",
            description = "Of the members labelled drifting at any time 90 to 180 days ago, how many had a"
                    + " membership cancelled within 90 days of the first such day.")
    @AiTool(kind = "read", summary = "Count how many members labelled drifting went on to cancel")
    public MemberInsightsLookBackDto lookBack(@RequestParam(required = false) @ValidObjectId String locationId) {
        return insights.lookBack(locationId);
    }
}
