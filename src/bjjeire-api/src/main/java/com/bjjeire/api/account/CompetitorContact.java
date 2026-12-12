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
        String accountId, String email, String phone, LocalDate dateOfBirth, Gender gender, Belt belt) {

    /** The same competitor with no email, phone or date of birth, for a coach or front desk (spec 007 FR-001b). */
    public CompetitorContact withoutPersonalDetails() {
        return new CompetitorContact(accountId, null, null, null, gender, belt);
    }
}
