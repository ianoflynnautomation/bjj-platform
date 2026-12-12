package com.bjjeire.api.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.PlainJWT;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

/** ADR-0012, ADR-0024: the unverified issuer only chooses which decoder validates the token. */
class RoutingJwtDecoderTest {
    private static final String ACCOUNT_ISSUER = "https://competitors.ciamlogin.com/competitors/v2.0";

    private final JwtDecoder fallback = token -> decoded(token, "fallback");
    private final JwtDecoder competitor = token -> decoded(token, "competitor");
    private static final String STAFF_ISSUER = "https://bjjeire.example";
    private final RoutingJwtDecoder decoder = new RoutingJwtDecoder(fallback, competitor, ACCOUNT_ISSUER);

    /** Spec 007 slice 5: the organisation's own staff issuer goes to the staff decoder, and nothing else does. */
    @Test
    void shouldSendStaffIssuerTokensToTheStaffDecoderOnly() {
        JwtDecoder staff = token -> decoded(token, "staff");
        RoutingJwtDecoder withStaff =
                new RoutingJwtDecoder(fallback, competitor, ACCOUNT_ISSUER, null, STAFF_ISSUER, staff);

        assertThat(withStaff.decode(tokenIssuedBy(STAFF_ISSUER)).getSubject()).isEqualTo("staff");
        assertThat(withStaff.decode(tokenIssuedBy(ACCOUNT_ISSUER)).getSubject()).isEqualTo("competitor");
        assertThat(withStaff.decode(tokenIssuedBy(STAFF_ISSUER + "/")).getSubject())
                .isEqualTo("fallback");
        // Without a staff decoder the issuer means nothing.
        assertThat(decoder.decode(tokenIssuedBy(STAFF_ISSUER)).getSubject()).isEqualTo("fallback");
    }

    /** ADR-0014: the old local organiser issuer is not trusted any more, local sign-in or not. */
    @Test
    void shouldSendTheRetiredLocalOrganiserIssuerToTheFallback() {
        JwtDecoder local = token -> decoded(token, "local");
        RoutingJwtDecoder withLocal = new RoutingJwtDecoder(fallback, competitor, ACCOUNT_ISSUER, local);

        assertThat(withLocal
                        .decode(tokenIssuedBy("https://local-sign-in.bjjeire.invalid"))
                        .getSubject())
                .isEqualTo("fallback");
    }

    @Test
    void shouldSendLocalCompetitorTokensToTheLocalDecoderOnlyWhenLocalSignInIsConfigured() {
        JwtDecoder local = token -> decoded(token, "local");
        RoutingJwtDecoder withLocal = new RoutingJwtDecoder(fallback, competitor, ACCOUNT_ISSUER, local);

        assertThat(withLocal
                        .decode(tokenIssuedBy(LocalSignInTokens.ACCOUNT_ISSUER))
                        .getSubject())
                .isEqualTo("local");
        assertThat(decoder.decode(tokenIssuedBy(LocalSignInTokens.ACCOUNT_ISSUER))
                        .getSubject())
                .isEqualTo("fallback");
    }

    @Test
    void shouldSendCompetitorIssuerTokensToTheCompetitorDecoder() {
        assertThat(decoder.decode(tokenIssuedBy(ACCOUNT_ISSUER)).getSubject()).isEqualTo("competitor");
    }

    @Test
    void shouldSendMicrosoftWorkTokensToTheFallbackDecoder() {
        assertThat(decoder.decode(tokenIssuedBy("https://login.microsoftonline.com/workforce/v2.0"))
                        .getSubject())
                .isEqualTo("fallback");
    }

    @Test
    void shouldSendTokensFromAnyOtherIssuerToTheFallbackDecoder() {
        assertThat(decoder.decode(tokenIssuedBy("https://evil.example/v2.0")).getSubject())
                .isEqualTo("fallback");
    }

    @Test
    void shouldSendUnparseableTokensToTheFallbackDecoder() {
        assertThat(decoder.decode("not a token").getSubject()).isEqualTo("fallback");
    }

    @Test
    void shouldNeverRouteToTheCompetitorDecoderWhenNoCompetitorIssuerIsConfigured() {
        RoutingJwtDecoder noCompetitors = new RoutingJwtDecoder(fallback, competitor, "");

        assertThat(noCompetitors.decode(tokenIssuedBy("")).getSubject()).isEqualTo("fallback");
    }

    /** An account tenant that cannot be reached, or is misconfigured, is a bad token, not a server error. */
    @Test
    void shouldReportAnInvalidTokenWhenTheCompetitorDecoderCannotBeInitialised() {
        JwtDecoder unreachable = token -> {
            throw new IllegalStateException("discovery failed");
        };
        RoutingJwtDecoder routing = new RoutingJwtDecoder(fallback, unreachable, ACCOUNT_ISSUER);

        assertThatThrownBy(() -> routing.decode(tokenIssuedBy(ACCOUNT_ISSUER))).isInstanceOf(BadJwtException.class);
    }

    /** After discovery has worked, a keys outage makes the decoder throw a plain JwtException, which would be a 500. */
    @Test
    void shouldReportAnInvalidTokenWhenTheCompetitorTenantFailsWhileValidating() {
        JwtDecoder keysUnavailable = token -> {
            throw new JwtException("An error occurred while attempting to decode the Jwt: keys unavailable");
        };
        RoutingJwtDecoder routing = new RoutingJwtDecoder(fallback, keysUnavailable, ACCOUNT_ISSUER);

        assertThatThrownBy(() -> routing.decode(tokenIssuedBy(ACCOUNT_ISSUER))).isInstanceOf(BadJwtException.class);
    }

    private static String tokenIssuedBy(String issuer) {
        return new PlainJWT(
                        new JWTClaimsSet.Builder().issuer(issuer).subject("u").build())
                .serialize();
    }

    private static Jwt decoded(String token, String subject) {
        return Jwt.withTokenValue(token)
                .header("alg", "none")
                .claim("sub", subject)
                .build();
    }
}
