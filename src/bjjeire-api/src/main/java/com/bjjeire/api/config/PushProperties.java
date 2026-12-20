package com.bjjeire.api.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Web Push for the members' app (spec 010 slice S8). The private key is a secret. A blank pair means push is not
 * configured and notices go by email.
 *
 * @param vapidPublicKey the key the phone uses to subscribe; also published in {@code /config.json}
 * @param vapidPrivateKey signs each push; never logged and never put in config
 * @param subject a {@code mailto:} or {@code https:} contact; blank uses the organisation's contact email
 */
@ConfigurationProperties(prefix = "bjj-platform.push")
public record PushProperties(String vapidPublicKey, String vapidPrivateKey, String subject) {
    public PushProperties {
        vapidPublicKey = vapidPublicKey == null ? "" : vapidPublicKey.trim();
        vapidPrivateKey = vapidPrivateKey == null ? "" : vapidPrivateKey.trim();
        subject = subject == null ? "" : subject.trim();
    }
}
