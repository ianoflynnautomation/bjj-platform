package com.bjjeire.api.web;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.config.BjjEireProperties;
import com.bjjeire.api.config.LocalSignInTokens;
import com.bjjeire.api.staff.StaffCommands.LocalStaffSignInCommand;
import com.bjjeire.api.staff.StaffDtos.StaffSessionDto;
import com.bjjeire.api.staff.StaffRefreshCookie;
import com.bjjeire.api.staff.StaffSessionService;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Signs anyone in, so the staff and account screens work in local development (ADR-0014).
 *
 * <p>Staff get a real staff session for a typed email, or the first owner, without a passkey (spec 007 slice 5): the
 * same token and refresh cookie a passkey sign-in gives.
 *
 * <p>Exists only under the {@code local} profile with {@code bjj-platform.local-sign-in.enabled};
 * {@code SecurityConfig} refuses to start with the property on under any other profile. Hidden from the published
 * OpenAPI document.
 */
@Hidden
@RestController
@RequiredArgsConstructor
@Profile(LocalSignInTokens.REQUIRED_PROFILE)
@ConditionalOnProperty(prefix = "bjj-platform.local-sign-in", name = "enabled", havingValue = "true")
public class LocalSignInController {
    private final BjjEireProperties properties;
    private final StaffSessionService staffSessions;
    private final Clock clock;

    /** Signs in as the staff login with this email, or as the first owner when there is no body or no email. */
    @PostMapping(ApiRoutes.LOCAL_SIGN_IN)
    public ResponseEntity<StaffSessionDto> signIn(
            @RequestBody(required = false) @Valid LocalStaffSignInCommand request) {
        StaffSessionService.SignedIn signedIn = staffSessions.localSignIn(request == null ? null : request.email());
        return StaffRefreshCookie.withSession(
                signedIn.session(), signedIn.refreshToken(), signedIn.refreshExpiresAt(), clock);
    }

    /** An account token for whoever typed this email; the same email is always the same competitor. */
    @PostMapping(ApiRoutes.LOCAL_ACCOUNT_SIGN_IN)
    public LocalSignInTokens.Issued signInAccount(@RequestBody @Valid AccountSignIn request) {
        return LocalSignInTokens.issueAccount(
                properties.localSignIn().secret(), properties.accountAuth().scope(), request.email(), clock);
    }

    /** @param email identifies the local competitor */
    public record AccountSignIn(
            @NotBlank @Email @Size(max = 254) String email) {}
}
