package com.bjjeire.api.organisation;

import com.bjjeire.api.common.ApiRoutes;
import io.swagger.v3.oas.annotations.Hidden;
import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * The platform's Stripe Connect webhook, interim until sub-record 008 (spec 007 research R10). Authenticated by the
 * {@code Stripe-Signature} header; the event is then fetched from Stripe by id. Hidden from the published OpenAPI: only
 * Stripe calls it.
 */
@Hidden
@RestController
@RequiredArgsConstructor
public class ConnectWebhookController {
    private final ConnectEventService connectEventService;

    @PostMapping(ApiRoutes.STRIPE_CONNECT_WEBHOOK)
    public ResponseEntity<Void> receiveConnectEvent(
            @RequestBody(required = false) byte[] body,
            @RequestHeader(name = "Stripe-Signature", required = false) String signature) {
        String payload = body == null ? "" : new String(body, StandardCharsets.UTF_8);
        connectEventService.handleWebhook(payload, signature);
        return ResponseEntity.ok().build();
    }
}
