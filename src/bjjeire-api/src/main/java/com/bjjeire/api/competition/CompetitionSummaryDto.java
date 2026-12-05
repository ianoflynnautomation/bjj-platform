package com.bjjeire.api.competition;

import com.bjjeire.api.common.Location;
import java.time.Instant;
import java.time.LocalDate;

/** A competition as a list shows it. */
public record CompetitionSummaryDto(
        String id,
        String slug,
        String name,
        LocalDate date,
        Location venue,
        int entryFeeCents,
        String currency,
        String locationId,
        String timeZone,
        Instant registrationOpensAt,
        Instant registrationClosesAt,
        Integer competitorLimit,
        int placesTaken,
        CompetitionStatus status,
        RegistrationState registrationState,
        int divisionCount) {

    /** The same summary with its registration state worked out for an instant. */
    CompetitionSummaryDto at(Instant now) {
        return new CompetitionSummaryDto(
                id,
                slug,
                name,
                date,
                venue,
                entryFeeCents,
                currency,
                locationId,
                timeZone,
                registrationOpensAt,
                registrationClosesAt,
                competitorLimit,
                placesTaken,
                status,
                CompetitionRules.registrationState(
                        status, registrationOpensAt, registrationClosesAt, competitorLimit, placesTaken, now),
                divisionCount);
    }
}
