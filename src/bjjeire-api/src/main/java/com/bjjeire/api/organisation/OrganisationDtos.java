package com.bjjeire.api.organisation;

import com.bjjeire.api.common.GeoCoordinates;
import java.time.Instant;

/** Wire shapes for the organisation and its locations. */
public final class OrganisationDtos {
    private OrganisationDtos() {}

    /**
     * What a visitor may see. {@code currency} is the default open location's; {@code feeBasisPoints} is the platform
     * fee, one rule for every organisation (spec 007 FR-011a).
     */
    public record OrganisationPublicDto(
            String name, String logoUrl, String faviconUrl, String contactEmail, String currency, int feeBasisPoints) {}

    /**
     * What an owner sees, including the payment mode and the financial year end, which is 31 December until the owner
     * sets another.
     */
    public record OrganisationAdminDto(
            String slug,
            String name,
            String logoUrl,
            String faviconUrl,
            String contactEmail,
            PaymentMode paymentMode,
            FinancialYearEnd financialYearEnd,
            Long version) {}

    public record LocationDto(
            String id,
            String name,
            LocationAddress address,
            GeoCoordinates coordinates,
            String timeZone,
            String currency,
            LocationState state,
            Instant closedAt,
            Long version) {}
}
