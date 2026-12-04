package com.bjjeire.api.account;

import com.bjjeire.api.competition.Belt;
import com.bjjeire.api.competition.Gender;
import java.time.LocalDate;

/**
 * The private details the organiser's sign-up list shows (FR-006). Never part of a public or competitor response.
 *
 * @param phone null when not given
 */
public record CompetitorContact(
        String accountId, String email, String phone, LocalDate dateOfBirth, Gender gender, Belt belt) {}
