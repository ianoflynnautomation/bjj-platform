package com.bjjeire.api.registration;

import com.bjjeire.api.common.PagedResponse;
import com.bjjeire.api.common.PaginationRequest;

/** The organiser's sign-up tools (FR-006, FR-007). */
public interface RegistrationAdminService {
    /**
     * Every sign-up of a competition in any status, oldest first, with the competitor's private details.
     *
     * @throws org.springframework.web.server.ResponseStatusException 404 for an unknown competition
     */
    PagedResponse<AdminRegistrationDto> list(String competitionId, PaginationRequest paginationRequest);

    /**
     * Sign-ups across every competition, oldest first, optionally of one status (#8003): the list the admin overview's
     * "awaiting payment" count links to.
     *
     * @param status null for every status
     */
    PagedResponse<AdminRegistrationDto> listAll(
            RegistrationStatus status, PaginationRequest paginationRequest, String basePath);

    /** Counts the sign-ups awaiting payment: the total of {@code listAll(AWAITING_PAYMENT, ...)} (#8003). */
    long countAwaitingPayment();

    /**
     * The same rows as {@link #list}, all of them, as CSV with a header row (RFC 4180).
     *
     * @throws org.springframework.web.server.ResponseStatusException 404 for an unknown competition
     */
    String exportCsv(String competitionId);

    /**
     * Moves a confirmed sign-up to any division of its competition, open or closed, with no eligibility check.
     *
     * @throws org.springframework.web.server.ResponseStatusException 404 when the sign-up or division is not in this
     *     competition; 409 {@code already-registered}, or when it is not confirmed
     */
    AdminRegistrationDto move(String competitionId, String registrationId, ChangeDivisionCommand command);

    /**
     * Rewrites the academy or affiliation of every sign-up of this competition whose key is one of {@code fromKeys}.
     *
     * @throws org.springframework.web.server.ResponseStatusException 404 for an unknown competition; 400
     *     {@code ACADEMY_GYM_RETIRED} when the command still names a directory gym
     */
    TeamMergeDto mergeTeams(String competitionId, MergeTeamsCommand command);
}
