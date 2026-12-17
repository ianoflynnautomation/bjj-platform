package com.bjjeire.api.belt;

import com.bjjeire.api.belt.BeltDtos.ProgressDto;
import com.bjjeire.api.common.AiTool;
import com.bjjeire.api.common.ApiRoutes;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The signed-in member's belts (#9233). */
@RestController
@RequestMapping(ApiRoutes.ME_PROGRESS)
@Profile("!seeder")
public class MeProgressController {
    private final BeltService belts;

    /** @param belts belt tracking */
    public MeProgressController(BeltService belts) {
        this.belts = belts;
    }

    /**
     * @param jwt the athlete; the subject is their athlete id
     * @return per system: rank, history, and what is left for the next step; empty when they are not a member
     */
    @GetMapping
    @AiTool(kind = "read", summary = "Show the signed-in member's belt progress")
    public List<ProgressDto> progress(@AuthenticationPrincipal Jwt jwt) {
        return belts.progress(jwt.getSubject());
    }
}
