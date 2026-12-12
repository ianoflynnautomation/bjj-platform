package com.bjjeire.api.staff;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.MailMessage;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import com.bjjeire.api.testsupport.SoftwarePasskey;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Helpers for the staff sign-in ITs (spec 007 slice 5). */
abstract class StaffIntegrationTest extends MongoIntegrationTest {
    private static final Pattern LINK = Pattern.compile("/staff/sign-in/link\\?token=([A-Za-z0-9%_\\-]+)");

    protected final JsonMapper json = JsonMapper.builder().build();

    /** The one-time token in the newest mail to {@code to}. */
    protected String linkTokenMailedTo(String to) {
        List<MailMessage> sent = mailer.sent().stream()
                .filter(message -> message.to().equalsIgnoreCase(to))
                .toList();
        assertThat(sent).as("mail to %s", to).isNotEmpty();
        Matcher matcher = LINK.matcher(sent.getLast().body());
        assertThat(matcher.find()).as("a sign-in link in the mail to %s", to).isTrue();
        return URLDecoder.decode(matcher.group(1), StandardCharsets.UTF_8);
    }

    protected ResponseEntity<String> invite(String email, String role, String locationsJson, String token) {
        return restTemplate.postForEntity(
                ApiRoutes.STAFF_ADMIN_LOGINS,
                jsonEntity(
                        "{ \"email\": \"" + email + "\", \"displayName\": \"New Person\", \"role\": \"" + role
                                + "\", \"locationIds\": " + locationsJson + " }",
                        token),
                String.class);
    }

    protected ResponseEntity<String> redeem(String linkToken) {
        return restTemplate.postForEntity(
                ApiRoutes.STAFF_SESSION + "/link/redeem",
                jsonEntity("{ \"token\": \"" + linkToken + "\" }", null),
                String.class);
    }

    protected JsonNode body(ResponseEntity<String> response) {
        return json.readTree(response.getBody());
    }

    protected String accessToken(ResponseEntity<String> session) {
        assertThat(session.getStatusCode()).isEqualTo(HttpStatus.OK);
        return body(session).at("/accessToken").asString();
    }

    /** The refresh token the response set in the cookie. */
    protected static String refreshCookie(ResponseEntity<String> session) {
        String header = session.getHeaders().getFirst(HttpHeaders.SET_COOKIE);
        assertThat(header).startsWith(StaffRefreshCookie.NAME + "=");
        return header.substring(StaffRefreshCookie.NAME.length() + 1, header.indexOf(';'));
    }

    protected ResponseEntity<String> refresh(String refreshToken) {
        return restTemplate.exchange(
                ApiRoutes.STAFF_SESSION + "/refresh", HttpMethod.POST, withCookie(refreshToken), String.class);
    }

    protected ResponseEntity<String> signOut(String refreshToken) {
        return restTemplate.exchange(
                ApiRoutes.STAFF_SESSION, HttpMethod.DELETE, withCookie(refreshToken), String.class);
    }

    private static HttpEntity<String> withCookie(String refreshToken) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (refreshToken != null) {
            headers.add(HttpHeaders.COOKIE, StaffRefreshCookie.NAME + "=" + refreshToken);
        }
        return new HttpEntity<>("", headers);
    }

    /** Registers a passkey on {@code device} for the login behind {@code accessToken}. */
    protected ResponseEntity<String> registerPasskey(String accessToken, SoftwarePasskey device) {
        JsonNode options = body(restTemplate.postForEntity(
                ApiRoutes.STAFF_ME + "/passkey/options", jsonEntity("", accessToken), String.class));
        String answer = json.writeValueAsString(json.createObjectNode()
                .put("ceremonyId", options.at("/ceremonyId").asString())
                .put("label", "Laptop")
                .set("credential", device.create(options.at("/publicKey"))));
        return restTemplate.postForEntity(
                ApiRoutes.STAFF_ME + "/passkey", jsonEntity(answer, accessToken), String.class);
    }

    protected ResponseEntity<String> passkeySignIn(SoftwarePasskey device) {
        JsonNode options = body(restTemplate.postForEntity(
                ApiRoutes.STAFF_SESSION + "/passkey/options", jsonEntity("", null), String.class));
        String answer = json.writeValueAsString(json.createObjectNode()
                .put("ceremonyId", options.at("/ceremonyId").asString())
                .set("credential", device.get(options.at("/publicKey"))));
        return restTemplate.postForEntity(ApiRoutes.STAFF_SESSION + "/passkey", jsonEntity(answer, null), String.class);
    }

    protected ResponseEntity<String> get(String path, String token) {
        return restTemplate.exchange(path, HttpMethod.GET, jsonEntity(null, token), String.class);
    }
}
