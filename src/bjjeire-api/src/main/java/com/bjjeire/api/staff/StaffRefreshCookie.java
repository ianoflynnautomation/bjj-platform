package com.bjjeire.api.staff;

import com.bjjeire.api.common.ApiRoutes;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;

/**
 * The refresh cookie (research R9): {@code HttpOnly}, {@code Secure}, {@code SameSite=Strict}, sent only to the staff
 * session routes. Scripts never read it, and another site cannot make the browser send it.
 *
 * <p>Beside it goes {@value #SIGNED_IN_NAME}, with the same life, which scripts may read. It holds no secret and the
 * API never reads it: it only tells the site's header that this browser holds a staff sign-in (#8002).
 */
public final class StaffRefreshCookie {
    public static final String NAME = "bjj_staff_refresh";
    public static final String PATH = ApiRoutes.STAFF_SESSION;
    public static final String SIGNED_IN_NAME = "bjj_staff_signed_in";

    private StaffRefreshCookie() {}

    /** A response carrying the session body, the cookie for its refresh token and the signed-in marker. */
    public static <T> ResponseEntity<T> withSession(T body, String refreshToken, Instant expiresAt, Clock clock) {
        Duration left = Duration.between(clock.instant(), expiresAt);
        Duration maxAge = left.isNegative() ? Duration.ZERO : left;
        return ResponseEntity.ok()
                .header(
                        HttpHeaders.SET_COOKIE,
                        base(refreshToken).maxAge(maxAge).build().toString(),
                        signedInMarker("1").maxAge(maxAge).build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(body);
    }

    /** The headers that remove both cookies. */
    public static String[] cleared() {
        return new String[] {
            base("").maxAge(Duration.ZERO).build().toString(),
            signedInMarker("").maxAge(Duration.ZERO).build().toString()
        };
    }

    private static ResponseCookie.ResponseCookieBuilder base(String value) {
        return ResponseCookie.from(NAME, value)
                .httpOnly(true)
                .secure(true)
                .sameSite("Strict")
                .path(PATH);
    }

    private static ResponseCookie.ResponseCookieBuilder signedInMarker(String value) {
        return ResponseCookie.from(SIGNED_IN_NAME, value)
                .httpOnly(false)
                .secure(true)
                .sameSite("Strict")
                .path("/");
    }
}
