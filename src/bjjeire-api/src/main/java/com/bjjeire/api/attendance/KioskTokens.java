package com.bjjeire.api.attendance;

import com.bjjeire.api.config.BjjEireProperties;
import com.bjjeire.api.config.KioskProperties;
import com.bjjeire.api.staff.StaffTokens;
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
 * Signs a paired tablet's token (constitution 1.7.0). Same issuer as staff, audience {@value #AUDIENCE}, so the two
 * never share a decoder. The subject is the check-in point and {@code loc} is its location. Revocation is checked by
 * {@link KioskTokenAuthentication}, not here.
 */
@Component
@Profile("!seeder")
@Slf4j
public class KioskTokens {
    public static final String AUDIENCE = "bjjeire-kiosk";
    public static final String LOCATION = "loc";
    public static final Duration LIFETIME = Duration.ofDays(400);

    private static final Duration CLOCK_SKEW = Duration.ofSeconds(30);
    private static final String REQUIRED_PROFILE = "local";

    private final String issuer;
    private final JwtEncoder encoder;
    private final JwtDecoder decoder;
    private final Clock clock;

    public KioskTokens(KioskProperties properties, BjjEireProperties platform, Environment environment, Clock clock) {
        boolean local = Arrays.asList(environment.getActiveProfiles()).contains(REQUIRED_PROFILE);
        String publicUrl = platform.organisation().publicUrl();
        this.issuer = publicUrl.isBlank() && local ? StaffTokens.LOCAL_ISSUER : publicUrl;
        ECKey key = signingKey(properties.signingKey(), local);
        this.clock = clock;
        this.encoder = new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(key)));
        NimbusJwtDecoder nimbus = NimbusJwtDecoder.withJwkSource(new ImmutableJWKSet<>(new JWKSet(key.toPublicJWK())))
                .jwsAlgorithm(SignatureAlgorithm.ES256)
                .build();
        nimbus.setJwtValidator(validator(issuer, clock));
        this.decoder = nimbus;
    }

    /** Checks signature, issuer, audience and expiry. Whether the tablet is still paired is checked by the caller. */
    public JwtDecoder decoder() {
        return decoder;
    }

    /** A token for one check-in point. The raw value is returned once and stored only as a hash. */
    public Issued issue(String pointId, String tokenId, String locationId) {
        Instant now = clock.instant();
        Instant expiresAt = now.plus(LIFETIME);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .audience(List.of(AUDIENCE))
                .subject(pointId)
                .id(tokenId)
                .issuedAt(now)
                .expiresAt(expiresAt)
                .claim(LOCATION, locationId)
                .build();
        String token = encoder.encode(JwtEncoderParameters.from(
                        JwsHeader.with(SignatureAlgorithm.ES256).build(), claims))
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
                throw new IllegalStateException("bjj-platform.kiosk.signing-key (BJJPLATFORM_KIOSK_SIGNINGKEY) is not"
                        + " set. Kiosk tokens need their own signing key; outside the 'local' profile it comes from"
                        + " the region's Key Vault.");
            }
            log.warn("No kiosk signing key is set: generating one for this local run. Paired tablets must be paired"
                    + " again after a restart.");
            try {
                return new ECKeyGenerator(Curve.P_256)
                        .keyID("local-kiosk-" + UUID.randomUUID())
                        .generate();
            } catch (JOSEException impossible) {
                throw new IllegalStateException("Could not generate a P-256 key", impossible);
            }
        }
        try {
            JWK jwk = JWK.parse(configured);
            if (!(jwk instanceof ECKey ec) || !Curve.P_256.equals(ec.getCurve()) || !ec.isPrivate()) {
                throw new IllegalStateException(
                        "bjj-platform.kiosk.signing-key must be a private EC P-256 JWK (it signs ES256 tokens)");
            }
            return ec;
        } catch (ParseException unreadable) {
            throw new IllegalStateException("bjj-platform.kiosk.signing-key is not a JWK", unreadable);
        }
    }

    /**
     * @param accessToken the bearer value
     * @param expiresAt when it stops working
     */
    public record Issued(String accessToken, Instant expiresAt) {}
}
