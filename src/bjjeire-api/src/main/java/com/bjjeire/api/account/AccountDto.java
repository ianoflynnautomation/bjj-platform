package com.bjjeire.api.account;

/**
 * The caller's own account. Carries no id, issuer or subject: no route takes an account id (#5009).
 *
 * @param email from the sign-in token, or null when it carries none
 * @param emailVerified whether the sign-in vouched for an email. Without one, guest orders cannot link (#7013)
 * @param competitorDetails null until the holder first gives them, at a competition sign-up (#7003, #7004)
 * @param profileComplete whether the account holds everything a competition sign-up needs
 * @param saved false before the first save: then only {@code email} and {@code emailVerified} are set and every other
 *     field is null
 */
public record AccountDto(
        String email,
        boolean emailVerified,
        String firstName,
        String lastName,
        CompetitorDetailsDto competitorDetails,
        boolean profileComplete,
        boolean saved) {
    /** The account of a signed-in holder who has not saved one yet. */
    static AccountDto unsaved(String email) {
        return new AccountDto(email, email != null, null, null, null, false, false);
    }
}
