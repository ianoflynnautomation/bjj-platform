package com.bjjeire.api.staff;

import com.bjjeire.api.common.StaffAccess;
import com.bjjeire.api.common.StaffRole;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Component;

/**
 * Turns a staff token into a caller (spec 007 FR-004, FR-005, FR-006). The decoder refuses a token whose login is no
 * longer active or whose grant has ended, so the caller gets 401. The converter applies the login's current role and
 * locations, not the ones in the token: a role change takes effect on the next request, within the directory's cache
 * time.
 */
@Component
@Profile("!seeder")
@RequiredArgsConstructor
public class StaffTokenAuthentication {
    private final StaffTokens tokens;
    private final StaffDirectory directory;
    private final Clock clock;

    /** Validates the token, then checks the login or grant behind it is still live. */
    public JwtDecoder decoder() {
        return token -> {
            Jwt jwt = tokens.decoder().decode(token);
            if (current(jwt).isEmpty()) {
                throw new BadJwtException("This staff sign-in has ended.");
            }
            return jwt;
        };
    }

    /** The authentication for a token the decoder accepted. */
    public StaffAuthentication convert(Jwt jwt) {
        StaffAccess access = current(jwt).orElseThrow(() -> new BadJwtException("This staff sign-in has ended."));
        List<GrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new SimpleGrantedAuthority(StaffRole.STAFF_AUTHORITY));
        authorities.add(new SimpleGrantedAuthority(access.role().authority()));
        if (access.support()) {
            authorities.add(new SimpleGrantedAuthority(StaffRole.SUPPORT_AUTHORITY));
        }
        return new StaffAuthentication(jwt, authorities, access);
    }

    private Optional<StaffAccess> current(Jwt jwt) throws JwtException {
        String grantId = jwt.getClaimAsString(StaffTokens.GRANT);
        if (grantId != null) {
            return directory
                    .grant(grantId)
                    .filter(grant -> grant.liveAt(clock.instant()))
                    .map(grant -> new StaffAccess(jwt.getSubject(), StaffRole.OWNER, Set.of(), null, grant.getId()));
        }
        String subject = jwt.getSubject();
        if (subject == null || subject.startsWith(StaffTokens.SUPPORT_SUBJECT_PREFIX)) {
            return Optional.empty();
        }
        return directory
                .login(subject)
                .filter(login -> login.getState() == StaffLoginState.ACTIVE)
                .map(login -> new StaffAccess(
                        subject,
                        login.getRole(),
                        login.getRole().everyLocation() ? Set.of() : Set.copyOf(login.getLocationIds()),
                        login.getId(),
                        null));
    }
}
