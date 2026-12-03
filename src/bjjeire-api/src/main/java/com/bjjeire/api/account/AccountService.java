package com.bjjeire.api.account;

import java.util.Optional;

/** The signed-in competitor's own profile. Every method acts on the caller only; none takes a competitor id. */
public interface AccountService {
    /**
     * Returns the caller's profile.
     *
     * @param caller the identity from the token
     * @return the profile; before the first save an unsaved one ({@code saved} false) holding only the email
     */
    AccountDto getOwn(AccountIdentity caller);

    /**
     * Creates or replaces the caller's profile. One profile per identity, however many saves race.
     *
     * @param caller the identity from the token; its email is stored
     * @param command the details
     * @return the saved profile
     * @throws org.springframework.web.server.ResponseStatusException 400 {@code UNKNOWN_GYM} when the academy names a
     *     gym that is not in the directory
     */
    AccountDto saveOwn(AccountIdentity caller, SaveAccountCommand command);

    /**
     * The caller's medal totals and competitions. Empty until results are recorded (slice 5).
     *
     * @param caller the identity from the token
     * @return the history
     */
    CompetitorHistoryDto getOwnHistory(AccountIdentity caller);

    /**
     * Deletes the caller's account (#7022): its sign-ups are anonymised and its orders released (#7023), then the
     * account and the sign-in identity are erased. From then on the identity's tokens are refused, even if the
     * directory could not be reached.
     *
     * @param caller the identity from the token
     * @throws org.springframework.web.server.ResponseStatusException 409 {@code account-deletion-blocked} while a
     *     sign-up is awaiting payment or confirmed in a competition that has not finished (#7027)
     */
    void deleteOwn(AccountIdentity caller);

    /**
     * Returns what a sign-up needs from the caller's profile.
     *
     * @param caller the signed-in competitor
     * @return the profile, or empty when none is saved
     */
    Optional<SignUpProfile> findSignUpProfile(AccountIdentity caller);

    /**
     * Returns what a sign-up needs from a competitor's profile, by profile id, for work done without a caller (a
     * profile change reaching the sign-ups).
     *
     * @param accountId profile id
     * @return the profile, or empty when the account is gone
     */
    Optional<SignUpProfile> findSignUpProfileById(String accountId);

    /**
     * The id of the caller's account, for work another feature records against it, such as an order placed signed in
     * (#7007).
     *
     * @param caller the identity from the token
     * @return the account id, or empty before the holder's first save
     */
    Optional<String> findId(AccountIdentity caller);

    /**
     * Who the caller's orders belong to: their account and their verified email. Refreshes the stored email from the
     * token first, so guest orders follow the email the sign-in vouches for now (#7015).
     *
     * @param caller the identity from the token
     * @return the owner, or empty before the holder's first save
     */
    Optional<AccountOrderOwner> findOrderOwner(AccountIdentity caller);

    /**
     * Returns the sign-in email of a competitor, for sign-up mail sent without a caller (the payment webhook).
     *
     * @param accountId profile id
     * @return the email, or empty when the account is gone or has none
     */
    Optional<String> findEmail(String accountId);

    /**
     * The private details of the given competitors, for the organiser's sign-up list (FR-006).
     *
     * @param accountIds profile ids; unknown ones, such as deleted accounts, are left out
     * @return by profile id
     */
    java.util.Map<String, CompetitorContact> findContacts(java.util.Collection<String> accountIds);
}
