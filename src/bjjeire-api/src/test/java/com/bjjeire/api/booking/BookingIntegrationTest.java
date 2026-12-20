package com.bjjeire.api.booking;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.member.Member;
import com.bjjeire.api.member.Payer;
import com.bjjeire.api.membership.Membership;
import com.bjjeire.api.membership.MembershipPlan;
import com.bjjeire.api.organisation.OrganisationIds;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import com.bjjeire.api.timetable.ClassSession;
import com.bjjeire.api.timetable.TimetableClass;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.bson.types.ObjectId;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Helpers for booking's integration tests. Adds no Spring configuration, so the shared context is reused. Members,
 * classes and sessions are stored directly; bookings go through the API.
 */
public abstract class BookingIntegrationTest extends MongoIntegrationTest {
    protected static final String HERE = OrganisationIds.BOOTSTRAP_LOCATION;
    protected static final String CLASS_ID = "b70000000000000000000001";
    protected static final JsonMapper JSON = JsonMapper.builder().build();
    protected static final String ADMIN = ApiRoutes.BOOKING + "/admin";

    @Autowired
    protected BookingSweep bookingSweep;

    /** Gym and Booking on at every location. */
    protected void bookingOn() {
        assertThat(putFeature("Gym", "allLocations").getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(putFeature("Booking", "allLocations").getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    protected ResponseEntity<String> putFeature(String feature, String scope) {
        return put(
                ApiRoutes.FEATURE_ADMIN + "/" + feature,
                "{\"scope\":\"%s\",\"version\":%d,\"confirmImpact\":true}".formatted(scope, featureVersion(feature)),
                OWNER_TOKEN);
    }

    protected ResponseEntity<String> putFeatureAt(String feature, String locationId) {
        return put(
                ApiRoutes.FEATURE_ADMIN + "/" + feature,
                "{\"scope\":\"chosenLocations\",\"locationIds\":[\"%s\"],\"version\":%d}"
                        .formatted(locationId, featureVersion(feature)),
                OWNER_TOKEN);
    }

    protected long featureVersion(String feature) {
        for (JsonNode row : body(get(ApiRoutes.FEATURE_ADMIN, OWNER_TOKEN))) {
            if (feature.equals(row.path("feature").asString())) {
                return row.path("version").asLong(0);
            }
        }
        return 0;
    }

    /** An active member signed in as {@code athleteId}, paying for themselves. @return the member id */
    protected String member(String name, String athleteId) {
        String memberId = new ObjectId().toHexString();
        String payerId = new ObjectId().toHexString();
        mongoTemplate.insert(Payer.builder()
                .id(payerId)
                .name(name)
                .email(athleteId + "@example.test")
                .athleteId(athleteId)
                .memberId(memberId)
                .memberIds(List.of(memberId))
                .build());
        mongoTemplate.insert(Member.builder()
                .id(memberId)
                .name(name)
                .email(athleteId + "@example.test")
                .athleteId(athleteId)
                .homeLocationId(HERE)
                .payerId(payerId)
                .state(Member.ACTIVE)
                .build());
        return memberId;
    }

    /** A class pack with {@code classesLeft} for the member. @return the membership id */
    protected String classPack(String memberId, int classesLeft) {
        String planId = new ObjectId().toHexString();
        mongoTemplate.insert(MembershipPlan.builder()
                .id(planId)
                .name("Ten classes")
                .kind(MembershipPlan.CLASS_PACK)
                .classCount(10)
                .locationIds(List.of(HERE))
                .anyOpenHours(true)
                .active(true)
                .build());
        String membershipId = new ObjectId().toHexString();
        mongoTemplate.insert(Membership.builder()
                .id(membershipId)
                .memberId(memberId)
                .planId(planId)
                .soldAtLocationId(HERE)
                .state(Membership.ACTIVE)
                .classesLeft(classesLeft)
                .billingMode(Membership.MANUAL)
                .build());
        return membershipId;
    }

    /** A weekly class whose booking is {@code booking}, and one session of it starting {@code startsIn} from now. */
    protected String session(Integer capacity, Duration startsIn, String booking) {
        if (mongoTemplate.findById(CLASS_ID, TimetableClass.class) == null) {
            mongoTemplate.insert(TimetableClass.builder()
                    .id(CLASS_ID)
                    .locationId(HERE)
                    .name("Fundamentals")
                    .discipline(TimetableClass.GI)
                    .weekday(1)
                    .startsAt("18:00")
                    .durationMinutes(60)
                    .capacity(capacity)
                    .booking(booking)
                    .active(true)
                    .build());
        }
        String sessionId = new ObjectId().toHexString();
        Instant starts = FIXED_NOW.plus(startsIn);
        mongoTemplate.insert(ClassSession.builder()
                .id(sessionId)
                .classId(CLASS_ID)
                .locationId(HERE)
                .startsAt(starts)
                .endsAt(starts.plus(Duration.ofHours(1)))
                .capacity(capacity)
                .booked(0)
                .state(ClassSession.SCHEDULED)
                .build());
        return sessionId;
    }

    protected String session(Integer capacity, Duration startsIn) {
        return session(capacity, startsIn, TimetableClass.BOOKING_OPTIONAL);
    }

    protected ResponseEntity<String> book(String sessionId, String athleteId) {
        return post(ApiRoutes.ME_BOOKING, "{\"sessionId\":\"%s\"}".formatted(sessionId), accountToken(athleteId));
    }

    protected ResponseEntity<String> joinWaitlist(String sessionId, String athleteId) {
        return post(
                ApiRoutes.ME_BOOKING,
                "{\"sessionId\":\"%s\",\"waitlist\":true}".formatted(sessionId),
                accountToken(athleteId));
    }

    protected ResponseEntity<String> cancel(String bookingId, String athleteId) {
        return restTemplate.exchange(
                ApiRoutes.ME_BOOKING + "/" + bookingId,
                HttpMethod.DELETE,
                jsonEntity(null, accountToken(athleteId)),
                String.class);
    }

    protected Booking stored(String bookingId) {
        return mongoTemplate.findById(bookingId, Booking.class);
    }

    protected int booked(String sessionId) {
        return mongoTemplate.findById(sessionId, ClassSession.class).getBooked();
    }

    protected static JsonNode body(ResponseEntity<String> response) {
        return JSON.readTree(response.getBody());
    }

    protected ResponseEntity<String> post(String path, String json, String token) {
        return restTemplate.exchange(path, HttpMethod.POST, jsonEntity(json, token), String.class);
    }

    protected ResponseEntity<String> put(String path, String json, String token) {
        return restTemplate.exchange(path, HttpMethod.PUT, jsonEntity(json, token), String.class);
    }

    protected ResponseEntity<String> get(String path, String token) {
        HttpHeaders headers = new HttpHeaders();
        if (token != null) {
            headers.setBearerAuth(token);
        }
        return restTemplate.exchange(path, HttpMethod.GET, new HttpEntity<>(headers), String.class);
    }
}
