package com.bjjeire.api.booking;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.MailMessage;
import com.bjjeire.api.timetable.ClassSession;
import com.bjjeire.api.timetable.TimetableClass;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;

/** A visitor books a trial class from the public page, and is offered membership after it ({@code #9244}). */
class TrialIT extends BookingIntegrationTest {

    @Test
    @Tag("#9244")
    void shouldConfirmATrialShowItOnTheClassListAndRefuseASecondForTheSameEmail() {
        bookingOn();
        String sessionId = session(10, Duration.ofHours(18));
        String off = session(10, Duration.ofHours(20), TimetableClass.BOOKING_OFF);
        // Its own class, with booking off: the helper's class allows booking.
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(off)),
                Update.update("classId", "b70000000000000000000002"),
                ClassSession.class);
        mongoTemplate.insert(TimetableClass.builder()
                .id("b70000000000000000000002")
                .locationId(HERE)
                .name("Open mat")
                .discipline(TimetableClass.OPEN_MAT)
                .weekday(1)
                .startsAt("20:00")
                .durationMinutes(60)
                .booking(TimetableClass.BOOKING_OFF)
                .active(true)
                .build());

        JsonNode offered = body(get(ApiRoutes.TRIAL + "?locationId=" + HERE, null));
        assertThat(offered).hasSize(1);
        assertThat(offered.get(0).path("sessionId").asString()).isEqualTo(sessionId);
        assertThat(offered.get(0).path("className").asString()).isEqualTo("Fundamentals");
        assertThat(offered.get(0).path("placesLeft").asInt()).isEqualTo(10);

        ResponseEntity<String> booked = trial(sessionId, "Eve Murphy", "Eve.Murphy@example.test");
        assertThat(booked.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        List<MailMessage> mail = mailer.awaitSent(1);
        assertThat(mail.getFirst().to()).isEqualTo("Eve.Murphy@example.test");
        assertThat(mail.getFirst().subject()).isEqualTo("Your trial class is booked");
        assertThat(booked(sessionId)).isEqualTo(1);

        JsonNode classList = body(get(ADMIN + "/session/" + sessionId, FRONT_DESK_TOKEN));
        assertThat(classList).hasSize(1);
        assertThat(classList.get(0).path("trial").asBoolean()).isTrue();
        assertThat(classList.get(0).path("memberName").asString()).isEqualTo("Eve Murphy");

        ResponseEntity<String> again = trial(sessionId, "Eve Murphy", "eve.murphy@EXAMPLE.test");
        assertThat(again.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(body(again).path("type").asString()).isEqualTo("urn:bjjeire:trial-limit");

        ResponseEntity<String> refused = trial(off, "Finn Ryan", "finn@example.test");
        assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(body(refused).path("type").asString()).isEqualTo("urn:bjjeire:booking-off");

        ResponseEntity<String> blank = trial(sessionId, " ", "not-an-email");
        assertThat(blank.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Tag("#9244")
    void shouldOfferMembershipOnceAfterTheClassAndMarkTheTrialConvertedWhenTheVisitorJoins() {
        bookingOn();
        String sessionId = session(10, Duration.ofHours(18));
        String bookingId = body(trial(sessionId, "Eve Murphy", "eve@example.test"))
                .path("bookingId")
                .asString();
        mailer.awaitSent(1);
        mailer.reset();
        Instant ended = mongoTemplate.findById(sessionId, ClassSession.class).getEndsAt();

        bookingSweep.runAt(ended.plus(Duration.ofMinutes(30)));
        bookingSweep.runAt(ended.plus(Duration.ofMinutes(40)));

        // The first sweep claimed the follow-up; the second found it claimed and sent nothing.
        assertThat(stored(bookingId).getFollowUpSentAt()).isEqualTo(ended.plus(Duration.ofMinutes(30)));
        List<MailMessage> offers = mailer.awaitSent(1);
        assertThat(offers).hasSize(1);
        assertThat(offers.getFirst().subject()).isEqualTo("Thanks for training with us");
        assertThat(offers.getFirst().body()).contains("/join");

        String planId = body(post(ApiRoutes.MEMBERSHIP_PLAN + "/admin", """
                        {"name":"Monthly","kind":"recurring","locationIds":["%s"],
                         "prices":[{"locationId":"%s","amount":6000,"currency":"EUR"}],
                         "period":"month","trialDays":0,"anyOpenHours":true,"active":true}
                        """.formatted(HERE, HERE), OWNER_TOKEN))
                .path("id")
                .asString();
        ResponseEntity<String> joined = post(ApiRoutes.MEMBER + "/admin", """
                {"name":"Eve Murphy","email":"EVE@example.test","homeLocationId":"%s","planId":"%s"}
                """.formatted(HERE, planId), OWNER_TOKEN);
        assertThat(joined.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        String memberId = body(joined).path("id").asString();

        assertThat(awaitConverted(bookingId)).isEqualTo(memberId);
    }

    @Test
    @Tag("#9244")
    void shouldRefuseATrialWhenTheClassIsFull() {
        bookingOn();
        String sessionId = session(1, Duration.ofHours(18));
        assertThat(trial(sessionId, "Eve Murphy", "eve@example.test").getStatusCode())
                .isEqualTo(HttpStatus.CREATED);

        ResponseEntity<String> full = trial(sessionId, "Finn Ryan", "finn@example.test");
        assertThat(full.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(body(full).path("type").asString()).isEqualTo("urn:bjjeire:session-full");
    }

    private ResponseEntity<String> trial(String sessionId, String name, String email) {
        return post(
                ApiRoutes.TRIAL,
                "{\"sessionId\":\"%s\",\"name\":\"%s\",\"email\":\"%s\"}".formatted(sessionId, name, email),
                null);
    }

    private String awaitConverted(String bookingId) {
        for (int attempt = 0; attempt < 50; attempt++) {
            String converted = stored(bookingId).getConvertedMemberId();
            if (converted != null) {
                return converted;
            }
            try {
                Thread.sleep(100);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return null;
            }
        }
        return null;
    }
}
