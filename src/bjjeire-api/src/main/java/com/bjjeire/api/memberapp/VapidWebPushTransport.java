package com.bjjeire.api.memberapp;

import com.bjjeire.api.config.BjjEireProperties;
import com.bjjeire.api.config.PushProperties;
import lombok.extern.slf4j.Slf4j;
import nl.martijndwars.webpush.Notification;
import nl.martijndwars.webpush.PushService;
import org.springframework.stereotype.Component;

/**
 * Web Push signed with this organisation's VAPID key. Missing keys, or a push the browser's service refuses, return
 * false so the notice goes by email. The private key is never logged. Subscription key strings are unpadded base64url:
 * {@link Notification} URL-decodes them, so standard base64 ({@code +}, {@code /}, {@code =}) is refused.
 */
@Component
@Slf4j
public class VapidWebPushTransport implements WebPushTransport {
    private final PushProperties push;
    private final BjjEireProperties properties;

    /** @param push the VAPID material @param properties the organisation, for the default subject */
    public VapidWebPushTransport(PushProperties push, BjjEireProperties properties) {
        this.push = push;
        this.properties = properties;
    }

    @Override
    public boolean send(String endpoint, String p256dh, String auth, String payload) {
        if (push.vapidPublicKey().isBlank()
                || push.vapidPrivateKey().isBlank()
                || payload == null
                || payload.isBlank()) {
            return false;
        }
        try {
            PushService service = new PushService();
            service.setPublicKey(push.vapidPublicKey());
            service.setPrivateKey(push.vapidPrivateKey());
            service.setSubject(subject());
            service.send(new Notification(
                    endpoint, p256dh, auth, payload.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
            return true;
        } catch (Exception failure) {
            log.warn("Web push was not accepted");
            return false;
        }
    }

    private String subject() {
        if (!push.subject().isBlank()) {
            return push.subject();
        }
        String email = properties.organisation().contactEmail();
        return email.isBlank() ? "mailto:desk@example.test" : "mailto:" + email;
    }
}
