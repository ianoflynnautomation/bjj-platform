package com.bjjeire.api.competition;

import com.bjjeire.api.common.Location;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** A competition with its divisions, as its page shows it. */
public record CompetitionDto(
        String id,
        String slug,
        String name,
        String description,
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
        List<DivisionDto> divisions,
        Long version) {

    /** The same competition with its registration state worked out for an instant. */
    CompetitionDto at(Instant now) {
        return new CompetitionDto(
                id,
                slug,
                name,
                description,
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
                divisions,
                version);
    }
}
