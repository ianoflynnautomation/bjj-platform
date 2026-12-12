package com.bjjeire.api.testsupport;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.ECDSASigner;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.text.ParseException;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;

/**
 * Signs staff tokens for integration tests with the test-only key in {@code src/test/resources/application.yml}, so the
 * shared tokens can be static constants. They are real ES256 tokens: the API validates them like any staff token, then
 * applies the login's current role and locations from the database (spec 007 FR-005).
 */
public final class StaffTestTokens {
    /** Must match {@code bjj-platform.staff.signing-key} in src/test/resources/application.yml. */
    static final String TEST_KEY =
            "{\"kty\":\"EC\",\"d\":\"Q5Kse31rqNLyN7_R9rCRybHB1vqZ3nOHMiyPoBwZQZo\",\"crv\":\"P-256\","
                    + "\"kid\":\"test-staff-key\",\"x\":\"bMXSV1JysJCLePXeqff7ry3uIhr5k_zgJHz5pOZFpqQ\","
                    + "\"y\":\"6BTxwYhpt2k5tUoZ-2bPv-ZQYm09byxQRTPkdzKMgU4\"}";

    /** Must match {@code bjj-platform.organisation.public-url}: the staff issuer. */
    public static final String ISSUER = "http://localhost:5173";

    public static final String AUDIENCE = "bjjeire-staff";

    private StaffTestTokens() {}

    /** A token for {@code subject} issued at {@code issuedAt}, valid 15 minutes. */
    public static String sign(String subject, String role, Instant issuedAt) {
        return sign(subject, role, issuedAt, ISSUER, AUDIENCE, null);
    }

    /** A token with every part chosen, for tests of what the API refuses. */
    public static String sign(
            String subject, String role, Instant issuedAt, String issuer, String audience, String grant) {
        try {
            ECKey key = ECKey.parse(TEST_KEY);
            JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder()
                    .issuer(issuer)
                    .audience(audience)
                    .subject(subject)
                    .jwtID(UUID.randomUUID().toString())
                    .issueTime(Date.from(issuedAt))
                    .expirationTime(Date.from(issuedAt.plus(Duration.ofMinutes(15))))
                    .claim("role", role)
                    .claim("loc", List.of("*"))
                    .claim("sv", 0L);
            if (grant != null) {
                claims.claim("grant", grant);
            }
            SignedJWT jwt = new SignedJWT(
                    new JWSHeader.Builder(JWSAlgorithm.ES256)
                            .keyID(key.getKeyID())
                            .build(),
                    claims.build());
            jwt.sign(new ECDSASigner(key));
            return jwt.serialize();
        } catch (ParseException | JOSEException failure) {
            throw new IllegalStateException("The test staff key is not usable", failure);
        }
    }
}
