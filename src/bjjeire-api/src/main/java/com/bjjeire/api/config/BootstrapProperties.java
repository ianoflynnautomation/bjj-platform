package com.bjjeire.api.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The first location, used when the organisation has none (spec 007 slice 4, research R8). A blank part falls back to
 * Ireland, {@code Europe/Dublin} and EUR inside the move.
 */
@ConfigurationProperties(prefix = "bjj-platform.bootstrap")
public record BootstrapProperties(Location location) {
    public BootstrapProperties {
        location = location == null ? new Location("", "", "", "", "", "", "", "") : location;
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
