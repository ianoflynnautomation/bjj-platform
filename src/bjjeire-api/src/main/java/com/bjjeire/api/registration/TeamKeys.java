package com.bjjeire.api.registration;

import com.bjjeire.api.account.Academy;
import com.bjjeire.api.bjjeirecompetition.AcademyNames;

/**
 * Grouping keys for academy and affiliation points (research R8; spec 006 research R3): the name trimmed, case-folded,
 * with runs of whitespace collapsed and accents stripped, so "Team X" and " téam x" count together.
 */
final class TeamKeys {
    private TeamKeys() {}

    static String academyKey(Academy academy) {
        return academy == null ? null : AcademyNames.academyKey(academy.name());
    }

    static String affiliationKey(String affiliation) {
        return AcademyNames.normalise(affiliation);
    }
}
