package com.bjjeire.api.attendance;

import com.bjjeire.api.config.AttendanceProperties;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/** The HMAC key member codes are computed with. Loaded once so a blank local key stays stable for the run. */
@Component
@Profile("!seeder")
@Slf4j
public class AttendanceCodeKey {
    private static final int BYTES = 32;
    private static final String REQUIRED_PROFILE = "local";

    private final byte[] key;

    public AttendanceCodeKey(AttendanceProperties properties, Environment environment) {
        boolean local = Arrays.asList(environment.getActiveProfiles()).contains(REQUIRED_PROFILE);
        this.key = decode(properties.codeKey(), local);
    }

    /** A copy of the key. Callers must not keep it longer than the check. */
    public byte[] bytes() {
        return key.clone();
    }

    private static byte[] decode(String configured, boolean local) {
        if (configured.isEmpty()) {
            if (!local) {
                throw new IllegalStateException(
                        "bjj-platform.attendance.code-key (BJJPLATFORM_ATTENDANCE_CODEKEY) is not set. Member codes"
                                + " need the organisation's code key; outside the 'local' profile it comes from the"
                                + " region's Key Vault.");
            }
            log.warn("No attendance code key is set: generating one for this local run. Printed codes change on"
                    + " restart.");
            byte[] generated = new byte[BYTES];
            new SecureRandom().nextBytes(generated);
            return generated;
        }
        try {
            byte[] decoded = Base64.getDecoder().decode(configured);
            if (decoded.length < BYTES) {
                throw new IllegalStateException("bjj-platform.attendance.code-key must be at least 32 bytes");
            }
            return decoded;
        } catch (IllegalArgumentException unreadable) {
            throw new IllegalStateException("bjj-platform.attendance.code-key is not base64", unreadable);
        }
    }
}
