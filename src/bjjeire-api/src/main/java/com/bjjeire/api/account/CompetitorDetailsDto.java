package com.bjjeire.api.account;

import com.bjjeire.api.bjjeirecompetition.Belt;
import com.bjjeire.api.bjjeirecompetition.Gender;
import java.time.LocalDate;

/** The caller's own competitor details. Only the holder and the organiser see them (FR-011). */
public record CompetitorDetailsDto(
        String middleName,
        String nationality,
        LocalDate dateOfBirth,
        Gender gender,
        Belt belt,
        Academy academy,
        String affiliation,
        String phone,
        PostalAddress address) {}
