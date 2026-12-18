package com.bjjeire.api.dashboard;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.attendance.Attendance;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.member.Member;
import com.bjjeire.api.membership.GymPayment;
import com.bjjeire.api.organisation.LocationState;
import com.bjjeire.api.organisation.OrganisationIds;
import com.bjjeire.api.organisation.OrganisationLocation;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import com.bjjeire.api.timetable.ClassSession;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * SC-005: the dashboard opens in under 3 seconds for an organisation of 20,000 members and 200 locations. The largest
 * planned organisation records about 3 million check-ins a year, so a month of them is seeded here.
 */
@Tag("performance")
@Tag("#9280")
class DashboardPerformanceIT extends MongoIntegrationTest {
    private static final int LOCATIONS = 200;
    private static final int MEMBERS = 20_000;
    private static final int SESSIONS_A_DAY = 5;
    private static final int CHECK_INS_A_DAY = 8_000;
    private static final int DAYS = 30;
    private static final LocalDate TODAY = LocalDate.parse("2026-05-31");

    @Test
    void shouldOpenTheDashboardInUnderThreeSecondsForTheLargestOrganisation() {
        List<String> locations = seedLocations();
        seedMembers(locations);
        seedSessionsAndCheckIns(locations);
        seedPayments(locations);
        for (String feature : List.of("Dashboard", "Gym", "Attendance", "Billing")) {
            ResponseEntity<String> on = restTemplate.exchange(
                    ApiRoutes.FEATURE_ADMIN + "/" + feature,
                    HttpMethod.PUT,
                    jsonEntity("{\"scope\":\"allLocations\",\"version\":0}", OWNER_TOKEN),
                    String.class);
            assertThat(on.getStatusCode()).isEqualTo(HttpStatus.OK);
        }
        featureFlags.evict();

        long started = System.nanoTime();
        ResponseEntity<String> dashboard = get(ApiRoutes.DASHBOARD + "/admin");
        Duration took = Duration.ofNanos(System.nanoTime() - started);

        assertThat(dashboard.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(dashboard.getBody()).contains("\"key\":\"activeMembers\",\"version\":1,\"value\":" + MEMBERS);
        assertThat(took).as("dashboard took %s", took).isLessThan(Duration.ofSeconds(3));
    }

    private List<String> seedLocations() {
        List<String> ids = new ArrayList<>(List.of(OrganisationIds.BOOTSTRAP_LOCATION));
        List<OrganisationLocation> locations = new ArrayList<>();
        for (int i = 1; i < LOCATIONS; i++) {
            String id = new ObjectId().toHexString();
            ids.add(id);
            locations.add(OrganisationLocation.builder()
                    .id(id)
                    .name("Location " + i)
                    .timeZone("Europe/Dublin")
                    .currency("EUR")
                    .state(LocationState.OPEN)
                    .version(0L)
                    .build());
        }
        mongoTemplate.insertAll(locations);
        return ids;
    }

    private void seedMembers(List<String> locations) {
        List<Member> members = new ArrayList<>(MEMBERS);
        for (int i = 0; i < MEMBERS; i++) {
            members.add(Member.builder()
                    .id(new ObjectId().toHexString())
                    .name("Member " + i)
                    .homeLocationId(locations.get(i % LOCATIONS))
                    .state(Member.ACTIVE)
                    .createdAt(FIXED_NOW.minus(Duration.ofDays(i % 365)))
                    .build());
        }
        mongoTemplate.insertAll(members);
    }

    private void seedSessionsAndCheckIns(List<String> locations) {
        List<ClassSession> sessions = new ArrayList<>();
        for (String location : locations) {
            for (int s = 0; s < SESSIONS_A_DAY; s++) {
                sessions.add(ClassSession.builder()
                        .id(new ObjectId().toHexString())
                        .classId(new ObjectId().toHexString())
                        .locationId(location)
                        .startsAt(FIXED_NOW.plus(Duration.ofHours(8L + 2 * s)))
                        .endsAt(FIXED_NOW.plus(Duration.ofHours(9L + 2 * s)))
                        .capacity(30)
                        .state(ClassSession.SCHEDULED)
                        .build());
            }
        }
        mongoTemplate.insertAll(sessions);
        for (int day = 0; day < DAYS; day++) {
            LocalDate on = TODAY.minusDays(day);
            List<Attendance> rows = new ArrayList<>(CHECK_INS_A_DAY);
            for (int i = 0; i < CHECK_INS_A_DAY; i++) {
                ClassSession session = sessions.get(i % sessions.size());
                rows.add(Attendance.builder()
                        .id(new ObjectId().toHexString())
                        .memberId(new ObjectId().toHexString())
                        .sessionId(day == 0 ? session.getId() : new ObjectId().toHexString())
                        .locationId(session.getLocationId())
                        .at(on.atStartOfDay(java.time.ZoneOffset.UTC).toInstant())
                        .sessionDate(on)
                        .method(Attendance.KIOSK)
                        .opId(new ObjectId().toHexString())
                        .build());
            }
            mongoTemplate.insertAll(rows);
        }
    }

    private void seedPayments(List<String> locations) {
        List<GymPayment> payments = new ArrayList<>(MEMBERS * 2);
        for (int i = 0; i < MEMBERS * 2; i++) {
            payments.add(GymPayment.builder()
                    .id(new ObjectId().toHexString())
                    .memberId(new ObjectId().toHexString())
                    .locationId(locations.get(i % LOCATIONS))
                    .processor(GymPayment.PROCESSOR_NONE)
                    .method(GymPayment.CASH)
                    .amount(6000)
                    .currency("EUR")
                    .status(i % 50 == 0 ? GymPayment.FAILED : GymPayment.SUCCEEDED)
                    .at(FIXED_NOW.minus(Duration.ofDays(i % 60)))
                    .build());
        }
        mongoTemplate.insertAll(payments);
    }

    private ResponseEntity<String> get(String path) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(OWNER_TOKEN);
        return restTemplate.exchange(path, HttpMethod.GET, new HttpEntity<>(headers), String.class);
    }
}
