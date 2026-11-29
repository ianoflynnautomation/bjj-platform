package com.bjjeire.api.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Collection;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

/** ADR-0012: authorities depend on which tenant issued the token. */
class IssuerAwareAuthoritiesConverterTest {
    private static final String WORKFORCE_ISSUER = "https://login.microsoftonline.com/workforce/v2.0";
    private static final String ACCOUNT_ISSUER = "https://competitors.ciamlogin.com/competitors/v2.0";
    private static final String ACCOUNT_SCOPE = "access_as_account";

    private final IssuerAwareAuthoritiesConverter converter =
            new IssuerAwareAuthoritiesConverter(ACCOUNT_ISSUER, ACCOUNT_SCOPE);

    @Test
    void shouldMapWorkforceScopeToScopeAuthority() {
        assertThat(authorities(jwt(WORKFORCE_ISSUER).claim("scp", "access_as_writer")))
                .containsExactly("SCOPE_access_as_writer");
    }

    @Test
    void shouldMapWorkforceRolesToRoleAuthorities() {
        assertThat(authorities(jwt(WORKFORCE_ISSUER).claim("roles", List.of("Tests.Invoke"))))
                .containsExactly("ROLE_Tests.Invoke");
    }

    @Test
    void shouldKeepMappingScopesWhenTokenHasNoIssuerClaim() {
        Jwt.Builder token =
                Jwt.withTokenValue("t").header("alg", "none").claim("sub", "u").claim("scope", "access_as_writer");

        assertThat(authorities(token)).containsExactly("SCOPE_access_as_writer");
    }

    @Test
    void shouldGrantOnlyCompetitorRoleWhenCompetitorTokenHasCompetitorScope() {
        assertThat(authorities(jwt(ACCOUNT_ISSUER).claim("scp", ACCOUNT_SCOPE))).containsExactly("ROLE_ACCOUNT");
    }

    /** ADR-0014: where local sign-in is on, its account issuer is an account tenant like the real one. */
    @Test
    void shouldTreatEveryConfiguredCompetitorIssuerTheSameWay() {
        IssuerAwareAuthoritiesConverter withLocal = new IssuerAwareAuthoritiesConverter(
                java.util.Set.of(ACCOUNT_ISSUER, LocalSignInTokens.ACCOUNT_ISSUER), ACCOUNT_SCOPE);

        assertThat(withLocal
                        .convert(jwt(LocalSignInTokens.ACCOUNT_ISSUER)
                                .claim("scope", "access_as_writer " + ACCOUNT_SCOPE)
                                .build())
                        .stream()
                        .map(GrantedAuthority::getAuthority))
                .containsExactly("ROLE_ACCOUNT");
        // Without local sign-in its issuer is no account tenant.
        assertThat(authorities(jwt(LocalSignInTokens.ACCOUNT_ISSUER).claim("scope", ACCOUNT_SCOPE)))
                .containsExactly("SCOPE_" + ACCOUNT_SCOPE);
    }

    @Test
    void shouldGrantNothingWhenCompetitorTokenLacksCompetitorScope() {
        assertThat(authorities(jwt(ACCOUNT_ISSUER).claim("scp", "openid profile")))
                .isEmpty();
    }

    /** #5037: an account tenant token can never carry the directory's writer authority. */
    @Test
    @Tag("#5037")
    void shouldNeverTurnCompetitorTenantScopesOrRolesIntoAuthorities() {
        Jwt.Builder token = jwt(ACCOUNT_ISSUER)
                .claim("scp", "access_as_writer " + ACCOUNT_SCOPE)
                .claim("roles", List.of("Admin", "Tests.Invoke"));

        assertThat(authorities(token)).containsExactly("ROLE_ACCOUNT");
    }

    @Test
    void shouldNotGrantCompetitorRoleToWorkforceTokenWithCompetitorScope() {
        assertThat(authorities(jwt(WORKFORCE_ISSUER).claim("scp", ACCOUNT_SCOPE)))
                .containsExactly("SCOPE_" + ACCOUNT_SCOPE);
    }

    @Test
    void shouldTreatBlankCompetitorIssuerAsNoCompetitorTenant() {
        IssuerAwareAuthoritiesConverter noCompetitors = new IssuerAwareAuthoritiesConverter("", ACCOUNT_SCOPE);
        Jwt token = Jwt.withTokenValue("t")
                .header("alg", "none")
                .claim("sub", "u")
                .claim("scp", ACCOUNT_SCOPE)
                .build();

        assertThat(noCompetitors.convert(token))
                .extracting(GrantedAuthority::getAuthority)
                .containsExactly("SCOPE_" + ACCOUNT_SCOPE);
    }

    private Collection<String> authorities(Jwt.Builder token) {
        return converter.convert(token.build()).stream()
                .map(GrantedAuthority::getAuthority)
                .toList();
    }

    private static Jwt.Builder jwt(String issuer) {
        return Jwt.withTokenValue("t")
                .header("alg", "none")
                .claim("sub", "user-1")
                .claim("iss", issuer);
    }
}
