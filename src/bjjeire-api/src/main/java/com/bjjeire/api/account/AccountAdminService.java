package com.bjjeire.api.account;

/** The organiser's account tools (User Story 7, research R8): find by exact email, view, delete. No editing. */
public interface AccountAdminService {
    /**
     * Finds the account whose verified email is exactly {@code email}, ignoring letter case and surrounding spaces only
     * (#7030). A partial email or a name finds nothing.
     *
     * @param email the email an incoming request names
     * @return the account with its competitor details, sign-ups and linked orders
     * @throws org.springframework.web.server.ResponseStatusException 404 when no account has that email
     */
    AdminAccountDto findByEmail(String email);

    /**
     * Deletes an account on its holder's request, with the rules and results of self-service deletion (#7031), recorded
     * as made by the organiser.
     *
     * @param accountId the account's id
     * @throws org.springframework.web.server.ResponseStatusException 404 when there is no such account; 409
     *     {@code account-deletion-blocked} while a sign-up is awaiting payment or confirmed (#7027)
     */
    void delete(String accountId);
}
