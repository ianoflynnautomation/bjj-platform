package com.bjjeire.api.account;

import com.bjjeire.api.bjjeirecompetition.Belt;
import com.bjjeire.api.bjjeirecompetition.Gender;
import java.time.LocalDate;

/**
 * What only a competition sign-up needs from an account (data-model.md § CompetitorDetails, research R11). Embedded in
 * {@link Account}, and null until the holder first gives it: someone who only shops is never asked for it.
 *
 * @param nationality ISO 3166-1 alpha-2
 * @param academy null means "no academy"
 * @param affiliation null for none
 * @param phone null when not given
 * @param address null when not given
 */
public record CompetitorDetails(
        String middleName,
        String nationality,
        LocalDate dateOfBirth,
        Gender gender,
        Belt belt,
        Academy academy,
        String affiliation,
        String phone,
        PostalAddress address) {

    /** Whether these details hold everything a sign-up needs besides the names (FR-015). */
    boolean isComplete() {
        return nationality != null && !nationality.isBlank() && dateOfBirth != null && gender != null && belt != null;
    }
}
