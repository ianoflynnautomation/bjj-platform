package com.bjjeire.api.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The staff issuer (spec 007 slice 5, ADR-0024, research R9).
 *
 * @param signingKey the organisation's token signing key: an EC P-256 JWK, as JSON, with its private part. In clusters
 *     it comes from the region's Key Vault. Under the {@code local} profile a blank key is replaced by one generated at
 *     start-up; anywhere else a blank key stops the API
 */
@ConfigurationProperties(prefix = "bjj-platform.staff")
public record StaffProperties(String signingKey) {
    public StaffProperties {
        signingKey = signingKey == null ? "" : signingKey.trim();
    }

    @Override
    public String toString() {
        return "StaffProperties[signingKey=" + (signingKey.isEmpty() ? "" : "***") + "]";
    }
}
