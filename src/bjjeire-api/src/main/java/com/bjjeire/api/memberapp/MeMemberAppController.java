package com.bjjeire.api.memberapp;

import com.bjjeire.api.common.AiTool;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.ValidObjectId;
import com.bjjeire.api.memberapp.MemberAppDtos.AthleteOrganisationsDto;
import com.bjjeire.api.memberapp.MemberAppDtos.KindsCommand;
import com.bjjeire.api.memberapp.MemberAppDtos.KindsDto;
import com.bjjeire.api.memberapp.MemberAppDtos.PushSubscriptionDto;
import com.bjjeire.api.memberapp.MemberAppDtos.SubscribeCommand;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** The signed-in member's phone: push, email kinds, and which organisation to open (spec 010 slice S8). */
@RestController
@Profile("!seeder")
public class MeMemberAppController {
    private final MemberAppService memberApp;

    /** @param memberApp subscriptions and the organisation list */
    public MeMemberAppController(MemberAppService memberApp) {
        this.memberApp = memberApp;
    }

    /**
     * @param jwt the athlete
     * @param command the browser's push subscription
     * @return the stored subscription; the same endpoint again is 409 and does not replay 201
     */
    @PostMapping(ApiRoutes.ME_PUSH)
    @AiTool(kind = "write", confirm = true, summary = "Register this phone for member notifications")
    public ResponseEntity<PushSubscriptionDto> subscribe(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody SubscribeCommand command) {
        PushSubscriptionDto created = memberApp.subscribe(jwt.getSubject(), command);
        return ResponseEntity.created(URI.create(ApiRoutes.ME_PUSH + "/" + created.id()))
                .body(created);
    }

    /** @param jwt the athlete @return their phones */
    @GetMapping(ApiRoutes.ME_PUSH)
    @AiTool(kind = "read", summary = "List the signed-in member's push subscriptions")
    public List<PushSubscriptionDto> subscriptions(@AuthenticationPrincipal Jwt jwt) {
        return memberApp.subscriptions(jwt.getSubject());
    }

    /**
     * @param jwt the athlete
     * @param id the subscription
     * @param command the four switches
     * @return the subscription as stored
     */
    @PutMapping(ApiRoutes.ME_PUSH + "/{id}/kinds")
    @AiTool(kind = "write", confirm = true, summary = "Choose which notices this phone receives")
    public PushSubscriptionDto kinds(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable @ValidObjectId String id,
            @Valid @RequestBody KindsCommand command) {
        return memberApp.kinds(jwt.getSubject(), id, command);
    }

    /** @param jwt the athlete @param id the subscription. A second delete is 404. */
    @DeleteMapping(ApiRoutes.ME_PUSH + "/{id}")
    @AiTool(kind = "write", confirm = true, summary = "Remove this phone from member notifications")
    public ResponseEntity<Void> unsubscribe(@AuthenticationPrincipal Jwt jwt, @PathVariable @ValidObjectId String id) {
        memberApp.unsubscribe(jwt.getSubject(), id);
        return ResponseEntity.noContent().build();
    }

    /** @param jwt the athlete @return email kinds, all on until they choose */
    @GetMapping(ApiRoutes.ME_NOTIFICATION_KINDS)
    @AiTool(kind = "read", summary = "Read which notices the signed-in member gets by email")
    public KindsDto notificationKinds(@AuthenticationPrincipal Jwt jwt) {
        return memberApp.notificationKinds(jwt.getSubject());
    }

    /**
     * @param jwt the athlete
     * @param command the four switches
     * @return the email kinds as stored
     */
    @PutMapping(ApiRoutes.ME_NOTIFICATION_KINDS)
    @AiTool(kind = "write", confirm = true, summary = "Choose which notices the signed-in member gets by email")
    public KindsDto setNotificationKinds(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody KindsCommand command) {
        return memberApp.setNotificationKinds(jwt.getSubject(), command);
    }

    /**
     * @param jwt the athlete
     * @return this organisation, plus any others the same athlete belongs to
     */
    @GetMapping(ApiRoutes.ME_ORGANISATIONS)
    @AiTool(kind = "read", summary = "List the organisations the signed-in athlete can open")
    public AthleteOrganisationsDto organisations(@AuthenticationPrincipal Jwt jwt) {
        return memberApp.organisations(jwt.getSubject());
    }
}
