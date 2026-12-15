package com.bjjeire.api.staff;

import com.bjjeire.api.common.StaffRole;
import com.bjjeire.api.config.BjjEireProperties;
import com.bjjeire.api.config.StaffProperties;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.gen.ECKeyGenerator;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import java.text.ParseException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Component;

/**
 * Signs and checks the organisation's staff access tokens (spec 007 slice 5, ADR-0024, research R9): ES256, 15 minutes,
 * issued by the organisation's public URL for the audience {@value #AUDIENCE}.
 *
 * <p>Claims: {@code sub} (the login id, or {@code support:} and the grant id), {@code role}, {@code loc} (location ids,
 * or {@code *} for every location), {@code sv} (the login's security version) and, under support access, {@code grant}.
 * The claims are what the login was when the token was issued; the request filter applies the login as it is now
 * ({@link StaffDirectory}, FR-005).
 */
@Component
@Profile("!seeder")
@Slf4j
public class StaffTokens {
    public static final String AUDIENCE = "bjjeire-staff";
    public static final Duration LIFETIME = Duration.ofMinutes(15);
    public static final String ROLE = "role";
    public static final String LOCATIONS = "loc";
    public static final String SECURITY_VERSION = "sv";
    public static final String GRANT = "grant";
    public static final String EVERY_LOCATION = "*";
    public static final String SUPPORT_SUBJECT_PREFIX = "support:";

    /** Issuer under the {@code local} profile when no public URL is set. Kiosk tokens use the same issuer. */
    public static final String LOCAL_ISSUER = "http://localhost:3000";

    private static final Duration CLOCK_SKEW = Duration.ofSeconds(30);
    private static final String REQUIRED_PROFILE = "local";

    private final String issuer;
    private final JwtEncoder encoder;
    private final JwtDecoder decoder;
    private final Clock clock;

    public StaffTokens(
            StaffProperties staffProperties, BjjEireProperties properties, Environment environment, Clock clock) {
        boolean local = Arrays.asList(environment.getActiveProfiles()).contains(REQUIRED_PROFILE);
        String publicUrl = properties.organisation().publicUrl();
        this.issuer = publicUrl.isBlank() && local ? LOCAL_ISSUER : publicUrl;
        ECKey key = signingKey(staffProperties.signingKey(), local);
        this.clock = clock;
        this.encoder = new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(key)));
        // Only the public half verifies: the decoder never holds the private key.
        NimbusJwtDecoder nimbus = NimbusJwtDecoder.withJwkSource(new ImmutableJWKSet<>(new JWKSet(key.toPublicJWK())))
                .jwsAlgorithm(SignatureAlgorithm.ES256)
                .build();
        nimbus.setJwtValidator(validator(issuer, clock));
        this.decoder = nimbus;
    }

    /** The issuer of every staff token: the organisation's public URL. */
    public String issuer() {
        return issuer;
    }

    /** Checks signature, issuer, audience and expiry. Whether the login is still active is checked by the caller. */
    public JwtDecoder decoder() {
        return decoder;
    }

    /** An access token for a login as it stands now. */
    public Issued issue(StaffLogin login) {
        List<String> locations =
                login.getRole().everyLocation() ? List.of(EVERY_LOCATION) : List.copyOf(login.getLocationIds());
        return sign(login.getId(), login.getRole(), locations, login.getSecurityVersion(), null, null);
    }

    /** An access token for an operator under {@code grant}: an owner's rights, never past the grant's end. */
    public Issued issueSupport(SupportGrant grant) {
        return sign(
                SUPPORT_SUBJECT_PREFIX + grant.getId(),
                StaffRole.OWNER,
                List.of(EVERY_LOCATION),
                0L,
                grant.getId(),
                grant.getEndsAt());
    }

    private Issued sign(
            String subject, StaffRole role, List<String> locations, long version, String grant, Instant notAfter) {
        Instant now = clock.instant();
        Instant expiresAt = now.plus(LIFETIME);
        if (notAfter != null && notAfter.isBefore(expiresAt)) {
            expiresAt = notAfter;
        }
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .audience(List.of(AUDIENCE))
                .subject(subject)
                .id(UUID.randomUUID().toString())
                .issuedAt(now)
                .expiresAt(expiresAt)
                .claim(ROLE, role.name())
                .claim(LOCATIONS, locations)
                .claim(SECURITY_VERSION, version);
        if (grant != null) {
            claims.claim(GRANT, grant);
        }
        String token = encoder.encode(JwtEncoderParameters.from(
                        JwsHeader.with(SignatureAlgorithm.ES256).build(), claims.build()))
                .getTokenValue();
        return new Issued(token, expiresAt);
    }

    private static OAuth2TokenValidator<Jwt> validator(String issuer, Clock clock) {
        JwtTimestampValidator timestamps = new JwtTimestampValidator(CLOCK_SKEW);
        timestamps.setClock(clock);
        return new DelegatingOAuth2TokenValidator<>(
                timestamps,
                new JwtIssuerValidator(issuer),
                new JwtClaimValidator<List<String>>(
                        JwtClaimNames.AUD, audience -> audience != null && audience.contains(AUDIENCE)));
    }

    private static ECKey signingKey(String configured, boolean local) {
        if (configured.isEmpty()) {
            if (!local) {
                throw new IllegalStateException("bjj-platform.staff.signing-key (BJJPLATFORM_STAFF_SIGNINGKEY) is not"
                        + " set. Staff tokens need the organisation's signing key; outside the 'local' profile it"
                        + " comes from the region's Key Vault.");
            }
            log.warn("No staff signing key is set: generating one for this local run. Staff sign-ins end on restart.");
            try {
                return new ECKeyGenerator(Curve.P_256)
                        .keyID("local-" + UUID.randomUUID())
                        .generate();
            } catch (JOSEException impossible) {
                throw new IllegalStateException("Could not generate a P-256 key", impossible);
            }
        }
        try {
            JWK jwk = JWK.parse(configured);
            if (!(jwk instanceof ECKey ec) || !Curve.P_256.equals(ec.getCurve()) || !ec.isPrivate()) {
                throw new IllegalStateException(
                        "bjj-platform.staff.signing-key must be a private EC P-256 JWK (it signs ES256 tokens)");
            }
            return ec;
        } catch (ParseException unreadable) {
            throw new IllegalStateException("bjj-platform.staff.signing-key is not a JWK", unreadable);
        }
    }

    /**
     * A signed token and when it stops working.
     *
     * @param accessToken the bearer value
     * @param expiresAt its expiry
     */
    public record Issued(String accessToken, Instant expiresAt) {}
}
