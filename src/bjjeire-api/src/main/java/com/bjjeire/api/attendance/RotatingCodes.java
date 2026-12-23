package com.bjjeire.api.attendance;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Member codes (spec 010 research R6). A rotating code is an HMAC of the member id and a 30-second window. A static
 * code is an HMAC the server can recompute; only its hash is stored. One window of skew is accepted either way.
 */
public final class RotatingCodes {
    public static final int WINDOW_SECONDS = 30;
    public static final int STATIC_LENGTH = 12;

    /** Between the member id and the rotating code. Base64url never contains it. */
    public static final char SEPARATOR = '.';

    private static final String HMAC = "HmacSHA256";
    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DECODER = Base64.getUrlDecoder();

    private RotatingCodes() {}

    /** The rotating code for {@code memberId} in the window that contains {@code at}. */
    public static String code(byte[] key, String memberId, Instant at) {
        return ENCODER.encodeToString(hmac(key, rotatingMessage(memberId, window(at))));
    }

    /**
     * What the member's phone shows: their id, a dot and the rotating code. A tablet needs the id to check the code.
     */
    public static String presentable(byte[] key, String memberId, Instant at) {
        return memberId + SEPARATOR + code(key, memberId, at);
    }

    /** @return true when {@code presented} is the code for {@code at}, or one window either side of it */
    public static boolean matches(byte[] key, String memberId, String presented, Instant at) {
        byte[] given = decode(presented);
        if (given == null) {
            return false;
        }
        long window = window(at);
        for (long delta = -1; delta <= 1; delta++) {
            if (MessageDigest.isEqual(given, hmac(key, rotatingMessage(memberId, window + delta)))) {
                return true;
            }
        }
        return false;
    }

    /** The printable static code for this generation. The same inputs always return the same code. */
    public static String staticCode(byte[] key, String memberId, int generation) {
        String full = ENCODER.encodeToString(hmac(key, "static:" + memberId + ":" + generation));
        return full.substring(0, Math.min(STATIC_LENGTH, full.length()));
    }

    /** Hex SHA-256 of {@code value}, which is what a static code is stored as. */
    public static String sha256Hex(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (GeneralSecurityException unavailable) {
            throw new IllegalStateException("SHA-256 is unavailable", unavailable);
        }
    }

    /** @return true when {@code storedHex} is the SHA-256 of {@code token} */
    public static boolean hashEquals(String storedHex, String token) {
        try {
            byte[] expected = java.util.HexFormat.of().parseHex(storedHex);
            byte[] actual = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return MessageDigest.isEqual(expected, actual);
        } catch (GeneralSecurityException | IllegalArgumentException invalid) {
            return false;
        }
    }

    private static long window(Instant at) {
        return Math.floorDiv(at.getEpochSecond(), WINDOW_SECONDS);
    }

    private static String rotatingMessage(String memberId, long window) {
        return memberId + ":" + window;
    }

    private static byte[] hmac(byte[] key, String message) {
        try {
            Mac mac = Mac.getInstance(HMAC);
            mac.init(new SecretKeySpec(key, HMAC));
            return mac.doFinal(message.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        } catch (GeneralSecurityException unavailable) {
            throw new IllegalStateException("HMAC-SHA256 is unavailable", unavailable);
        }
    }

    private static byte[] decode(String presented) {
        if (presented == null || presented.isBlank()) {
            return null;
        }
        try {
            return DECODER.decode(presented);
        } catch (IllegalArgumentException malformed) {
            return null;
        }
    }
}
