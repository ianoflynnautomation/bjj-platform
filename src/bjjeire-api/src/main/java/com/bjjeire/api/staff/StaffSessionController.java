package com.bjjeire.api.staff;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.staff.StaffCommands.PasskeySignInCommand;
import com.bjjeire.api.staff.StaffCommands.RedeemLinkCommand;
import com.bjjeire.api.staff.StaffCommands.SignInLinkCommand;
import com.bjjeire.api.staff.StaffDtos.PasskeyOptionsDto;
import com.bjjeire.api.staff.StaffDtos.StaffSessionDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Staff sign-in (spec 007 slice 5, ADR-0024). Public: these routes are how a staff member gets a token. The refresh
 * token travels only in the {@value StaffRefreshCookie#NAME} cookie.
 */
@Tag(name = "Staff sign-in")
@RestController
@Profile("!seeder")
@RequiredArgsConstructor
@RequestMapping(ApiRoutes.STAFF_SESSION)
public class StaffSessionController {
    private static final String PROBLEM = "application/problem+json";

    private final StaffSessionService sessionService;
    private final Clock clock;

    @PostMapping("/link")
    @Operation(
            summary = "Ask for a sign-in link",
            description = "Always 202, whether or not the email is a staff login. An active login is mailed a link"
                    + " that works once within 15 minutes.")
    @ApiResponse(responseCode = "202", description = "Accepted")
    public ResponseEntity<Void> requestStaffSignInLink(@RequestBody @Valid SignInLinkCommand command) {
        sessionService.requestLink(command.email());
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/link/redeem")
    @Operation(
            summary = "Sign in with a mailed link",
            description = "An invitation (first sign-in, which makes the login active), a sign-in link, or a support"
                    + " link. Each works once. Sets the refresh cookie.")
    @ApiResponse(responseCode = "200", description = "Signed in")
    @ApiResponse(
            responseCode = "401",
            description = "The link is unknown, used or expired",
            content = @Content(mediaType = PROBLEM))
    public ResponseEntity<StaffSessionDto> redeemStaffSignInLink(@RequestBody @Valid RedeemLinkCommand command) {
        return session(sessionService.redeemLink(command.token()));
    }

    @PostMapping("/passkey/options")
    @Operation(
            summary = "Start a passkey sign-in",
            description = "Options for navigator.credentials.get. Answer within 5 minutes.")
    public ResponseEntity<PasskeyOptionsDto> startStaffPasskeySignIn() {
        return ResponseEntity.ok(sessionService.passkeyOptions());
    }

    @PostMapping("/passkey")
    @Operation(summary = "Sign in with a passkey", description = "Sets the refresh cookie.")
    @ApiResponse(responseCode = "200", description = "Signed in")
    @ApiResponse(
            responseCode = "401",
            description = "The passkey did not verify, or the login is not active",
            content = @Content(mediaType = PROBLEM))
    public ResponseEntity<StaffSessionDto> signInWithStaffPasskey(@RequestBody @Valid PasskeySignInCommand command) {
        return session(sessionService.signInWithPasskey(command.ceremonyId(), command.credential()));
    }

    @PostMapping("/refresh")
    @Operation(
            summary = "Renew the access token",
            description = "Exchanges the refresh cookie for a new access token and a new cookie. Presenting a cookie"
                    + " that was already exchanged ends the whole sign-in.")
    @ApiResponse(responseCode = "200", description = "Renewed")
    @ApiResponse(
            responseCode = "401",
            description = "No valid cookie, or the login was removed",
            content = @Content(mediaType = PROBLEM))
    public ResponseEntity<StaffSessionDto> refreshStaffSession(
            @CookieValue(name = StaffRefreshCookie.NAME, required = false) String refreshToken) {
        return session(sessionService.refresh(refreshToken));
    }

    @DeleteMapping
    @Operation(summary = "Sign out", description = "Ends the sign-in the refresh cookie belongs to and clears it.")
    @ApiResponse(responseCode = "204", description = "Signed out")
    public ResponseEntity<Void> signOutStaff(
            @CookieValue(name = StaffRefreshCookie.NAME, required = false) String refreshToken) {
        sessionService.signOut(refreshToken);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, StaffRefreshCookie.cleared())
                .build();
    }

    private ResponseEntity<StaffSessionDto> session(StaffSessionService.SignedIn signedIn) {
        return StaffRefreshCookie.withSession(
                signedIn.session(), signedIn.refreshToken(), signedIn.refreshExpiresAt(), clock);
    }
}
