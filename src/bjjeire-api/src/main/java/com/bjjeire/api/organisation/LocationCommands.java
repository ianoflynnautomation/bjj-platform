package com.bjjeire.api.organisation;

import com.bjjeire.api.common.GeoCoordinates;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** What an owner sends to add or change a location. */
public final class LocationCommands {
    private LocationCommands() {}

    public record LocationAddressCommand(
            @NotBlank @Size(max = 120) String street,
            @NotBlank @Size(max = 16) String postcode,
            @NotBlank @Size(max = 80) String city,
            @Size(max = 80) String region,
            @NotBlank @ValidCountry String country) {}

    public record CreateLocationCommand(
            @NotBlank @Size(max = 80) String name,
            @NotNull @Valid LocationAddressCommand address,
            @Valid GeoCoordinates coordinates,
            @NotBlank @ValidTimeZone String timeZone,
            @NotBlank @ValidCurrency String currency) {}

    public record UpdateLocationCommand(
            @NotBlank @Size(max = 80) String name,
            @NotNull @Valid LocationAddressCommand address,
            @Valid GeoCoordinates coordinates,
            @NotBlank @ValidTimeZone String timeZone,
            @NotBlank @ValidCurrency String currency,
            @NotNull Long version) {}

    public record CloseLocationCommand(@NotNull Long version) {}
}
