package com.bjjeire.api.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The kiosk issuer (spec 010 slice S3, constitution 1.7.0). A separate key from the staff key, so a tablet token cannot
 * be mistaken for a staff sign-in.
 *
 * @param signingKey a private EC P-256 JWK, as JSON. Under the {@code local} profile a blank key is generated for the
 *     run; anywhere else a blank key stops the API
 */
@ConfigurationProperties(prefix = "bjj-platform.kiosk")
public record KioskProperties(String signingKey) {
    public KioskProperties {
        signingKey = signingKey == null ? "" : signingKey.trim();
    }

    @Override
    public String toString() {
        return "KioskProperties[signingKey=" + (signingKey.isEmpty() ? "" : "***") + "]";
    }
}
