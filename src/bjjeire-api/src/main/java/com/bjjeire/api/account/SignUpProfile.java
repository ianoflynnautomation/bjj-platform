package com.bjjeire.api.account;

import com.bjjeire.api.bjjeirecompetition.Belt;
import com.bjjeire.api.bjjeirecompetition.Gender;
import java.time.LocalDate;

/**
 * What a sign-up needs from the caller's profile. Never serialised: the {@code registration} package copies only the
 * public fields (name, academy, affiliation) into a sign-up (FR-011).
 *
 * @param accountId the profile's id, which sign-ups refer to
 * @param email from the sign-in, for the Checkout page and the confirmation mail
 * @param displayName first and last name, as competitor lists show it
 * @param academy null for "no academy"
 * @param affiliation null for none
 * @param profileComplete whether every field a sign-up needs is present
 */
public record SignUpProfile(
        String accountId,
        String email,
        String displayName,
        LocalDate dateOfBirth,
        Gender gender,
        Belt belt,
        Academy academy,
        String affiliation,
        boolean profileComplete) {
    static SignUpProfile of(Account account) {
        CompetitorDetails details = account.getCompetitorDetails();
        return new SignUpProfile(
                account.getId(),
                account.getEmail(),
                displayName(account),
                details == null ? null : details.dateOfBirth(),
                details == null ? null : details.gender(),
                details == null ? null : details.belt(),
                details == null ? null : details.academy(),
                details == null ? null : details.affiliation(),
                account.isProfileComplete());
    }

    static String displayName(Account account) {
        return (account.getFirstName() + " " + account.getLastName()).trim();
    }
}
