package com.bjjeire.api.member;

import java.text.Normalizer;
import java.util.Locale;

/** How a member is told apart: the email when they have one, otherwise the name and date of birth. */
public final class MemberIdentity {
    private MemberIdentity() {}

    /** @return the trimmed lower-case email, or null when there is none */
    public static String email(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return raw.trim().toLowerCase(Locale.ROOT);
    }

    /**
     * @param name the member's name
     * @param dateOfBirth an ISO date
     * @return the key stored when the member has no email
     */
    public static String key(String name, String dateOfBirth) {
        String normalised = Normalizer.normalize(name, Normalizer.Form.NFKC)
                .trim()
                .toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", " ");
        return normalised + "|" + dateOfBirth;
    }
}
