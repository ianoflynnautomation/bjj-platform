package com.bjjeire.api.config;

import com.nimbusds.jwt.JWTParser;
import java.text.ParseException;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

/**
 * Chooses the decoder for a bearer token from its issuer (ADR-0012, ADR-0024).
 *
 * <p>The issuer is read before the signature is checked, and is used for nothing but this choice: the chosen decoder
 * validates signature, issuer and audience for its own issuer. Staff tokens go to the organisation's own staff issuer,
 * account tokens to the athlete tenant, and local account tokens to the local decoder where local sign-in is on. A
 * token that cannot be parsed, or that names any other issuer (a Microsoft work token among them, since spec 007 slice
 * 5), goes to the fallback decoder, which refuses it.
 */
public final class RoutingJwtDecoder implements JwtDecoder {
    private final JwtDecoder fallback;
    private final JwtDecoder account;
    private final String accountIssuer;
    private final JwtDecoder local;
    private final String staffIssuer;
    private final JwtDecoder staff;

    public RoutingJwtDecoder(JwtDecoder fallback, JwtDecoder account, String accountIssuer) {
        this(fallback, account, accountIssuer, null);
    }

    /**
     * Adds the local account issuer (ADR-0014).
     *
     * @param local decoder for {@link LocalSignInTokens#ACCOUNT_ISSUER}, or null where local sign-in is off; then that
     *     issuer goes to the fallback decoder like any other unknown issuer
     */
    public RoutingJwtDecoder(JwtDecoder fallback, JwtDecoder account, String accountIssuer, JwtDecoder local) {
        this(fallback, account, accountIssuer, local, "", null);
    }

    /**
     * Adds the staff issuer (ADR-0024).
     *
     * @param staffIssuer the organisation's own issuer; blank means no staff token is trusted
     * @param staff the decoder for it
     */
    public RoutingJwtDecoder(
            JwtDecoder fallback,
            JwtDecoder account,
            String accountIssuer,
            JwtDecoder local,
            String staffIssuer,
            JwtDecoder staff) {
        this.fallback = fallback;
        this.account = account;
        this.accountIssuer = accountIssuer == null ? "" : accountIssuer.trim();
        this.local = local;
        this.staffIssuer = staffIssuer == null ? "" : staffIssuer.trim();
        this.staff = staff;
    }

    @Override
    public Jwt decode(String token) throws JwtException {
        String issuer = unverifiedIssuer(token);
        if (staff != null && !staffIssuer.isEmpty() && staffIssuer.equals(issuer)) {
            return staff.decode(token);
        }
        if (local != null && LocalSignInTokens.ACCOUNT_ISSUER.equals(issuer)) {
            return local.decode(token);
        }
        if (accountIssuer.isEmpty() || !accountIssuer.equals(issuer)) {
            return fallback.decode(token);
        }
        try {
            return account.decode(token);
        } catch (BadJwtException invalid) {
            throw invalid;
        } catch (RuntimeException unavailable) {
            // Discovery or a keys fetch against the account tenant failed. Spring Security turns any
            // JwtException that is not a BadJwtException into a 500. The caller presented a token this API
            // cannot validate: that is a 401, and must never be a server error an anonymous caller can provoke.
            throw new BadJwtException("The account token could not be validated.", unavailable);
        }
    }

    private static String unverifiedIssuer(String token) {
        try {
            return JWTParser.parse(token).getJWTClaimsSet().getIssuer();
        } catch (ParseException | RuntimeException unparseable) {
            return null;
        }
    }
}
