package com.bjjeire.api.competition;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

public final class CompetitionMapper {
    private CompetitionMapper() {}

    public static CompetitionDto toDto(Competition competition, Instant now) {
        return toDto(competition, now, CompetitionRules.ZONE);
    }

    public static CompetitionDto toDto(Competition competition, Instant now, ZoneId zone) {
        return new CompetitionDto(
                competition.getId(),
                competition.getSlug(),
                competition.getName(),
                competition.getDescription(),
                competition.getDate(),
                competition.getVenue(),
                competition.getEntryFeeCents(),
                competition.getCurrency(),
                competition.getLocationId(),
                zone.getId(),
                competition.getRegistrationOpensAt(),
                competition.getRegistrationClosesAt(),
                competition.getCompetitorLimit(),
                competition.getPlacesTaken(),
                competition.getStatus(),
                registrationState(competition, now),
                divisions(competition).stream().map(CompetitionMapper::toDto).toList(),
                competition.getVersion());
    }

    public static CompetitionSummaryDto toSummary(Competition competition, Instant now) {
        return toSummary(competition, now, CompetitionRules.ZONE);
    }

    public static CompetitionSummaryDto toSummary(Competition competition, Instant now, ZoneId zone) {
        return new CompetitionSummaryDto(
                competition.getId(),
                competition.getSlug(),
                competition.getName(),
                competition.getDate(),
                competition.getVenue(),
                competition.getEntryFeeCents(),
                competition.getCurrency(),
                competition.getLocationId(),
                zone.getId(),
                competition.getRegistrationOpensAt(),
                competition.getRegistrationClosesAt(),
                competition.getCompetitorLimit(),
                competition.getPlacesTaken(),
                competition.getStatus(),
                registrationState(competition, now),
                divisions(competition).size());
    }

    public static DivisionDto toDto(Division division) {
        return new DivisionDto(
                division.getId(),
                division.getDiscipline(),
                division.getGender(),
                division.getAgeCategory(),
                division.getBelt(),
                division.getWeightClass());
    }

    public static Division toDivision(DivisionDto dto, String id) {
        return Division.builder()
                .id(id)
                .discipline(dto.discipline())
                .gender(dto.gender())
                .ageCategory(dto.ageCategory())
                .belt(dto.belt())
                .weightClass(dto.weightClass().trim())
                .build();
    }

    private static RegistrationState registrationState(Competition competition, Instant now) {
        return CompetitionRules.registrationState(
                competition.getStatus(),
                competition.getRegistrationOpensAt(),
                competition.getRegistrationClosesAt(),
                competition.getCompetitorLimit(),
                competition.getPlacesTaken(),
                now);
    }

    private static List<Division> divisions(Competition competition) {
        return competition.getDivisions() == null ? List.of() : competition.getDivisions();
    }
}
