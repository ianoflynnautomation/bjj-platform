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
 */
public final class StaffRefreshCookie {
    public static final String NAME = "bjj_staff_refresh";
    public static final String PATH = ApiRoutes.STAFF_SESSION;

    private StaffRefreshCookie() {}

    /** A response carrying the session body and the cookie for its refresh token. */
    public static <T> ResponseEntity<T> withSession(T body, String refreshToken, Instant expiresAt, Clock clock) {
        Duration maxAge = Duration.between(clock.instant(), expiresAt);
        ResponseCookie cookie = base(refreshToken)
                .maxAge(maxAge.isNegative() ? Duration.ZERO : maxAge)
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(body);
    }

    /** The header that removes the cookie. */
    public static String cleared() {
        return base("").maxAge(Duration.ZERO).build().toString();
    }

    private static ResponseCookie.ResponseCookieBuilder base(String value) {
        return ResponseCookie.from(NAME, value)
                .httpOnly(true)
                .secure(true)
                .sameSite("Strict")
                .path(PATH);
    }
}
