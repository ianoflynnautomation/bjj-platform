package com.bjjeire.api.organisation;

import com.bjjeire.api.common.ApiRoutes;
import io.swagger.v3.oas.annotations.Hidden;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * Where the control plane forwards a Connect event id (ADR-0025). Unused by callers until sub-record 008. Mesh only in
 * clusters; the platform service token is checked here, and the event is fetched from Stripe, so a forged forward
 * confirms nothing. Hidden from the published OpenAPI: it is not part of the public contract.
 */
@Hidden
@RestController
@RequiredArgsConstructor
public class InternalStripeEventController {
    static final String SERVICE_TOKEN_HEADER = "X-Platform-Service-Token";

    private final ConnectEventService connectEventService;

    /**
     * @param eventId the Stripe event, {@code evt_...}
     * @param account the connected account it belongs to, {@code acct_...}
     */
    public record ForwardedStripeEvent(String eventId, String account) {}

    @PostMapping(ApiRoutes.INTERNAL_STRIPE_EVENTS)
    public ResponseEntity<Void> receiveForwardedEvent(
            @RequestHeader(name = SERVICE_TOKEN_HEADER, required = false) String serviceToken,
            @RequestBody ForwardedStripeEvent event) {
        connectEventService.handleForwarded(serviceToken, event.eventId(), event.account());
        return ResponseEntity.ok().build();
    }
}
