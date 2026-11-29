package com.bjjeire.api.account;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Creates the caller's account, or replaces its basic details (research R11). The email is never in the body: it comes
 * from the sign-in.
 *
 * @param competitorDetails null or absent leaves the stored competitor details as they are, so a page that shows basic
 *     details only cannot erase them; present, it replaces them
 */
public record SaveAccountCommand(
        @NotBlank @Size(max = 60) String firstName,
        @NotBlank @Size(max = 60) String lastName,
        @Valid SaveCompetitorDetailsCommand competitorDetails) {}
