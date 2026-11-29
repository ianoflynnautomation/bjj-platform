package com.bjjeire.api.config;

import com.nimbusds.jwt.JWTParser;
import java.text.ParseException;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

/**
 * Chooses the decoder for a bearer token from its issuer (ADR-0012).
 *
 * <p>The issuer is read before the signature is checked, and is used for nothing but this choice: the chosen decoder
 * validates signature, issuer and audience for its own tenant. A token that cannot be parsed, or that names any issuer
 * other than the account tenant, goes to the workforce decoder, which rejects what it does not recognise.
 */
public final class RoutingJwtDecoder implements JwtDecoder {
    private final JwtDecoder workforce;
    private final JwtDecoder account;
    private final String accountIssuer;
    private final JwtDecoder local;

    public RoutingJwtDecoder(JwtDecoder workforce, JwtDecoder account, String accountIssuer) {
        this(workforce, account, accountIssuer, null);
    }

    /**
     * Adds the local sign-in issuer (ADR-0014).
     *
     * @param local decoder for {@link LocalSignInTokens#ISSUER} and {@link LocalSignInTokens#ACCOUNT_ISSUER}, or null
     *     where local sign-in is off; then that issuer goes to the workforce decoder like any other unknown issuer
     */
    public RoutingJwtDecoder(JwtDecoder workforce, JwtDecoder account, String accountIssuer, JwtDecoder local) {
        this.workforce = workforce;
        this.account = account;
        this.accountIssuer = accountIssuer == null ? "" : accountIssuer.trim();
        this.local = local;
    }

    @Override
    public Jwt decode(String token) throws JwtException {
        String issuer = unverifiedIssuer(token);
        if (local != null
                && (LocalSignInTokens.ISSUER.equals(issuer) || LocalSignInTokens.ACCOUNT_ISSUER.equals(issuer))) {
            return local.decode(token);
        }
        if (accountIssuer.isEmpty() || !accountIssuer.equals(issuer)) {
            return workforce.decode(token);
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
