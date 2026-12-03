package com.bjjeire.api.account;

/** The account holder's data export (accounts User Story 6). Acts on the caller only. */
public interface AccountExportService {
    /**
     * Collects everything BJJ Éire holds about the caller (#7028) and nothing about anyone else (#7029). Each export is
     * recorded for the organiser by the account id alone (FR-026).
     *
     * @param caller the identity from the token
     * @return the export; before the first save it holds only the sign-in email
     * @throws org.springframework.web.server.ResponseStatusException 429 {@code rate-limit-exceeded} after five exports
     *     within an hour
     */
    AccountDataExportDto exportOwn(AccountIdentity caller);
}
