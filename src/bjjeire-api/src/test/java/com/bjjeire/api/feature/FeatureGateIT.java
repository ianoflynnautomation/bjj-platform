package com.bjjeire.api.feature;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import com.bjjeire.api.web.OrganisationFeatureGate;
import com.bjjeire.api.web.OrganisationFeatureGates;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** Each new feature's routes answer 404 before authentication while it is off everywhere. */
class FeatureGateIT extends MongoIntegrationTest {
    private static final List<String> ENABLE_ORDER = List.of(
            "Gym",
            "Attendance",
            "BeltTracking",
            "Billing",
            "Booking",
            "PointOfSale",
            "FacilityAccess",
            "MemberApp",
            "Dashboard",
            "Reporting",
            "AttendanceAnalytics",
            "RevenueForecasting",
            "MemberInsights");

    /** Routes a guest writes with no token once their feature is on: joining online (#9211). */
    private static final List<String> GUEST_WRITES = List.of(ApiRoutes.JOIN);

    @Test
    void shouldLetAGuestReachJoinOnceBillingIsOn() {
        switchOn("Gym");
        switchOn("Billing");

        ResponseEntity<String> response = post(ApiRoutes.JOIN);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void shouldHideASwitchedOffFeatureBeforeAskingForAToken() {
        for (OrganisationFeatureGate gate : OrganisationFeatureGates.ALL) {
            assertHidden(gate.prefixes().get(0));
        }
    }

    @Test
    void shouldNotLetAMemberRouteSwallowMemberInsights() {
        switchOn("Gym");
        switchOn("Attendance");

        ResponseEntity<String> members = post(ApiRoutes.MEMBER);
        ResponseEntity<String> insights = post(ApiRoutes.MEMBER_INSIGHTS);
        ResponseEntity<String> attendance = post(ApiRoutes.ATTENDANCE);
        ResponseEntity<String> analytics = post(ApiRoutes.ATTENDANCE_ANALYTICS);

        assertThat(members.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(insights.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(attendance.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(analytics.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void shouldAskForATokenOnceTheFeatureIsOn() {
        for (String feature : ENABLE_ORDER) {
            switchOn(feature);
        }
        for (OrganisationFeatureGate gate : OrganisationFeatureGates.ALL) {
            String path = gate.prefixes().stream()
                    .filter(prefix -> !GUEST_WRITES.contains(prefix))
                    .findFirst()
                    .orElseThrow();
            ResponseEntity<String> response = post(path);
            assertThat(response.getStatusCode()).as(gate.flag().wireName()).isEqualTo(HttpStatus.UNAUTHORIZED);
            assertThat(response.getHeaders().getFirst(HttpHeaders.WWW_AUTHENTICATE))
                    .isNotBlank();
        }
    }

    private void assertHidden(String path) {
        ResponseEntity<String> response = post(path);
        assertThat(response.getStatusCode()).as(path).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).contains("urn:bjjeire:not-found");
        assertThat(response.getHeaders().getFirst(HttpHeaders.WWW_AUTHENTICATE)).isNull();
    }

    private void switchOn(String feature) {
        ResponseEntity<String> response = restTemplate.exchange(
                ApiRoutes.FEATURE_ADMIN + "/" + feature,
                HttpMethod.PUT,
                jsonEntity("{\"scope\":\"allLocations\",\"version\":0}"),
                String.class);
        assertThat(response.getStatusCode()).as(feature).isEqualTo(HttpStatus.OK);
    }

    private ResponseEntity<String> post(String path) {
        return restTemplate.exchange(path, HttpMethod.POST, new HttpEntity<>(new HttpHeaders()), String.class);
    }
}
