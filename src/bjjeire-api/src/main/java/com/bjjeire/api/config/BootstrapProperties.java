package com.bjjeire.api.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * What the start-up move creates when it is absent (spec 007, research R8): the first location (slice 4) and the first
 * owner's invitation (slice 5, #9132). A blank location part falls back to Ireland, {@code Europe/Dublin} and EUR
 * inside the move. A blank owner email invites nobody.
 */
@ConfigurationProperties(prefix = "bjj-platform.bootstrap")
public record BootstrapProperties(Location location, String ownerEmail) {
    public BootstrapProperties {
        location = location == null ? new Location("", "", "", "", "", "", "", "") : location;
        ownerEmail = ownerEmail == null ? "" : ownerEmail.trim();
    }

    public record Location(
            String name,
            String street,
            String postcode,
            String city,
            String region,
            String country,
            String timeZone,
            String currency) {}
}
