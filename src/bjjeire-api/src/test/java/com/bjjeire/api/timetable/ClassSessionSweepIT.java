package com.bjjeire.api.timetable;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.organisation.OrganisationIds;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import net.javacrumbs.shedlock.core.LockConfiguration;
import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.core.SimpleLock;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Eight weeks of sessions, once, and a one-off change that leaves the class alone. */
class ClassSessionSweepIT extends MongoIntegrationTest {
    private static final String HERE = OrganisationIds.BOOTSTRAP_LOCATION;
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    private ClassSessionSweep sweep;

    @Autowired
    private LockProvider lockProvider;

    @Autowired
    private TimetableService timetable;

    @Test
    void shouldWriteEightWeeksOnceAndSkipWhileAnotherCopyHoldsTheLock() throws Exception {
        insertSundayClass();
        sweep.sweep();
        assertThat(sessions()).isEmpty();

        gymOn();
        SimpleLock held = lockProvider
                .lock(new LockConfiguration(Instant.now(), "classSessionSweep", Duration.ofMinutes(30), Duration.ZERO))
                .orElseThrow();
        sweep.sweep();
        assertThat(sessions()).isEmpty();
        held.unlock();

        sweep.sweep();
        assertThat(sessions()).hasSize(8);
        assertThat(sessions().getFirst().getStartsAt()).isEqualTo(Instant.parse("2026-05-31T18:00:00Z"));
        sweep.sweep();
        assertThat(sessions()).hasSize(8);
    }

    @Test
    void shouldWriteEachSessionOnceWhenTwoCopiesSweepTogether() throws Exception {
        gymOn();
        insertSundayClass();

        CompletableFuture.allOf(CompletableFuture.runAsync(sweep::sweep), CompletableFuture.runAsync(sweep::sweep))
                .get(10, TimeUnit.SECONDS);

        assertThat(sessions()).hasSize(8);
    }

    @Test
    void shouldEditTheSessionAndLeaveTheClassWhenOneOccurrenceMoves() {
        gymOn();
        String classId = body(post(ApiRoutes.TIMETABLE + "/admin/class", sundayClassJson(), OWNER_TOKEN))
                .path("id")
                .asString();
        assertThat(sessions()).hasSize(8);
        ClassSession first = sessions().getFirst();

        ResponseEntity<String> moved = put(ApiRoutes.TIMETABLE + "/admin/session/" + first.getId(), """
                {"startsAt":"2026-05-31T19:00:00Z","endsAt":"2026-05-31T20:30:00Z","version":0}
                """, OWNER_TOKEN);

        assertThat(moved.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(body(moved).path("version").asLong()).isEqualTo(1);
        assertThat(body(moved).path("startsAt").asString()).isEqualTo("2026-05-31T19:00:00Z");
        TimetableClass unchanged = mongoTemplate.findById(classId, TimetableClass.class);
        assertThat(unchanged.getStartsAt()).isEqualTo("19:00");
        assertThat(unchanged.getWeekday()).isEqualTo(7);
        assertThat(unchanged.getVersion()).isZero();
        JsonNode listed = body(get(ApiRoutes.TIMETABLE + "/admin/class", OWNER_TOKEN));
        assertThat(listed.path("data").get(0).path("startsAt").asString()).isEqualTo("19:00");
        assertThat(listed.path("data").get(0).path("version").asLong()).isZero();
    }

    @Test
    void shouldGiveTheLastPlaceToOneCaller() throws Exception {
        gymOn();
        post(ApiRoutes.TIMETABLE + "/admin/class", """
                {"name":"Sunday Gi","locationId":"%s","discipline":"gi","weekday":7,"startsAt":"19:00",
                 "durationMinutes":90,"capacity":1,"booking":"required","active":true}
                """.formatted(HERE), OWNER_TOKEN);
        String sessionId = sessions().getFirst().getId();

        CompletableFuture<Boolean> first = CompletableFuture.supplyAsync(() -> timetable.reservePlace(sessionId));
        CompletableFuture<Boolean> second = CompletableFuture.supplyAsync(() -> timetable.reservePlace(sessionId));

        int taken = (first.get(5, TimeUnit.SECONDS) ? 1 : 0) + (second.get(5, TimeUnit.SECONDS) ? 1 : 0);
        assertThat(taken).isEqualTo(1);
        assertThat(mongoTemplate.findById(sessionId, ClassSession.class).getBooked())
                .isEqualTo(1);
    }

    private void insertSundayClass() {
        mongoTemplate.insert(TimetableClass.builder()
                .id("c10000000000000000000021")
                .locationId(HERE)
                .name("Sunday Gi")
                .discipline(TimetableClass.GI)
                .weekday(7)
                .startsAt("19:00")
                .durationMinutes(90)
                .booking(TimetableClass.BOOKING_OPTIONAL)
                .active(true)
                .version(0L)
                .build());
    }

    private static String sundayClassJson() {
        return """
                {"name":"Sunday Gi","locationId":"%s","discipline":"gi","weekday":7,"startsAt":"19:00",
                 "durationMinutes":90,"booking":"optional","active":true}
                """.formatted(HERE);
    }

    private List<ClassSession> sessions() {
        return mongoTemplate.find(
                Query.query(Criteria.where("locationId").is(HERE)).with(Sort.by("startsAt")), ClassSession.class);
    }

    private void gymOn() {
        assertThat(put(ApiRoutes.FEATURE_ADMIN + "/Gym", "{\"scope\":\"allLocations\",\"version\":0}", OWNER_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    private ResponseEntity<String> post(String path, String json, String token) {
        ResponseEntity<String> response =
                restTemplate.exchange(path, HttpMethod.POST, jsonEntity(json, token), String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return response;
    }

    private ResponseEntity<String> put(String path, String json, String token) {
        return restTemplate.exchange(path, HttpMethod.PUT, jsonEntity(json, token), String.class);
    }

    private ResponseEntity<String> get(String path, String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return restTemplate.exchange(path, HttpMethod.GET, new HttpEntity<>(headers), String.class);
    }

    private static JsonNode body(ResponseEntity<String> response) {
        return JSON.readTree(response.getBody());
    }
}
