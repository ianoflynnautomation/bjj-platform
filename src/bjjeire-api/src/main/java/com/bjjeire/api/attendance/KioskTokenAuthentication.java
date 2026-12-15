package com.bjjeire.api.attendance;

import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

/**
 * Turns a kiosk token into a caller that can only check in (constitution 1.7.0). A revoked tablet, or a token whose
 * hash is not the one stored for that point, is refused here so the caller gets 401.
 */
@Component
@Profile("!seeder")
public class KioskTokenAuthentication {
    public static final String AUTHORITY = "CHECK_IN_KIOSK";

    private final KioskTokens tokens;
    private final MongoTemplate mongoTemplate;

    public KioskTokenAuthentication(KioskTokens tokens, MongoTemplate mongoTemplate) {
        this.tokens = tokens;
        this.mongoTemplate = mongoTemplate;
    }

    /** Validates the token, then checks the tablet is still paired. */
    public JwtDecoder decoder() {
        return token -> {
            Jwt jwt = tokens.decoder().decode(token);
            CheckInPoint point = mongoTemplate.findById(jwt.getSubject(), CheckInPoint.class);
            if (!paired(point, jwt, token)) {
                throw new BadJwtException("This kiosk is no longer paired.");
            }
            return jwt;
        };
    }

    /** The authentication for a token the decoder accepted. It holds {@value #AUTHORITY} and nothing else. */
    public AbstractAuthenticationToken convert(Jwt jwt) {
        return new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority(AUTHORITY)));
    }

    private static boolean paired(CheckInPoint point, Jwt jwt, String token) {
        if (point == null || point.getRevokedAt() != null || point.getTokenId() == null) {
            return false;
        }
        if (!point.getTokenId().equals(jwt.getId())) {
            return false;
        }
        return RotatingCodes.hashEquals(point.getDeviceTokenHash(), token);
    }
}
