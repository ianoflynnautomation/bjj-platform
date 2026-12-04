package com.bjjeire.api.account;

import com.bjjeire.api.common.ApiRoutes;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The signed-in competitor's own profile. Every route needs an account tenant token ({@code SecurityConfig}) and acts
 * on the caller only: there is no route that takes a competitor id (#5009).
 */
@Tag(name = "Account")
@SecurityRequirement(name = "BearerAuth")
@RestController
@RequiredArgsConstructor
@RequestMapping(ApiRoutes.ACCOUNT + "/me")
public class AccountController {
    private static final String PROBLEM = "application/problem+json";
    private static final String EXPORT_FILENAME = "bjjeire-account-data.json";

    private final AccountService accountService;
    private final AccountExportService exportService;

    @GetMapping
    @Operation(
            summary = "Get your profile",
            description = "Before your first save the profile is returned with saved false, your sign-in email and"
                    + " every other field null.")
    @ApiResponse(responseCode = "200", description = "Your profile, saved or not yet")
    public ResponseEntity<AccountDto> getOwnProfile(@Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(accountService.getOwn(AccountIdentity.from(jwt)));
    }

    @PutMapping
    @Operation(
            summary = "Create or replace your profile",
            description = "Safe to retry: one profile per account. The email is taken from your sign-in, not the body."
                    + " An academy is a typed name; null means no academy. The Irish directory has closed, so a gymId is"
                    + " refused with 400 ACADEMY_GYM_RETIRED.")
    @ApiResponse(responseCode = "200", description = "The saved profile")
    @ApiResponse(
            responseCode = "400",
            description = "Validation failed, or ACADEMY_GYM_RETIRED",
            content = @Content(mediaType = PROBLEM))
    @ApiResponse(
            responseCode = "401",
            description = "Not signed in, or the account was deleted while this save was in flight",
            content = @Content(mediaType = PROBLEM))
    public ResponseEntity<AccountDto> saveOwnProfile(
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt,
            @RequestBody @Valid SaveAccountCommand command) {
        return ResponseEntity.ok(accountService.saveOwn(AccountIdentity.from(jwt), command));
    }

    @GetMapping("/competitions")
    @Operation(summary = "Get your medal totals and the competitions you entered")
    public ResponseEntity<CompetitorHistoryDto> getOwnHistory(
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(accountService.getOwnHistory(AccountIdentity.from(jwt)));
    }

    @GetMapping(value = "/export", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Download your data",
            description = "Everything BJJ Éire holds about you, as one JSON file named bjjeire-account-data.json: your"
                    + " details, competitor details, every competition sign-up with its payment, refund and medal, and"
                    + " every merch order linked to your account. Nothing about anyone else, and no payment provider"
                    + " ids; BJJ Éire never holds card details. Each download is recorded. Five downloads an hour;"
                    + " past that 429 rate-limit-exceeded with Retry-After.")
    @ApiResponse(responseCode = "200", description = "The file")
    @ApiResponse(
            responseCode = "429",
            description = "rate-limit-exceeded: too many downloads in the last hour",
            content = @Content(mediaType = PROBLEM))
    public ResponseEntity<AccountDataExportDto> exportOwnData(
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_JSON)
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(EXPORT_FILENAME)
                                .build()
                                .toString())
                // Personal data: never kept by a browser or proxy cache.
                .cacheControl(CacheControl.noStore())
                .body(exportService.exportOwn(AccountIdentity.from(jwt)));
    }

    @DeleteMapping
    @Operation(
            summary = "Delete your account",
            description = "Erases your account, details and competitor details, and your sign-in; earlier sessions are"
                    + " refused from then on. Your merch orders are released: kept for accounting until their"
                    + " retention ends, linked to no account, never linked again, and still fulfilled. Returns 409"
                    + " account-deletion-blocked while a competition sign-up is awaiting payment or confirmed in a"
                    + " competition that has not finished; an open merch order never blocks it.")
    @ApiResponse(responseCode = "204", description = "The account is deleted")
    @ApiResponse(
            responseCode = "409",
            description = "account-deletion-blocked: cancel your sign-ups first",
            content = @Content(mediaType = PROBLEM))
    public ResponseEntity<Void> deleteOwnAccount(@Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
        accountService.deleteOwn(AccountIdentity.from(jwt));
        return ResponseEntity.noContent().build();
    }
}
