package com.bjjeire.api.booking;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.MailMessage;
import com.bjjeire.api.organisation.LocationState;
import com.bjjeire.api.organisation.OrganisationLocation;
import com.bjjeire.api.timetable.ClassSession;
import com.bjjeire.api.timetable.TimetableClass;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;

/** Places, the waitlist and its moves ({@code #9240}, {@code #9241}), and Booking switched per location. */
class BookingIT extends BookingIntegrationTest {

    @Test
    @Tag("#9240")
    void shouldGiveTheLastPlaceToExactlyOneOfTwoMembersAndOfferTheOtherTheWaitlist() throws Exception {
        bookingOn();
        member("Aoife Byrne", "aoife");
        member("Brian Kelly", "brian");
        String sessionId = session(1, Duration.ofHours(18));

        List<ResponseEntity<String>> answers = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            List<Callable<ResponseEntity<String>>> calls =
                    List.of(() -> book(sessionId, "aoife"), () -> book(sessionId, "brian"));
            for (Future<ResponseEntity<String>> answer : pool.invokeAll(calls)) {
                answers.add(answer.get());
            }
        }

        assertThat(answers)
                .extracting(ResponseEntity::getStatusCode)
                .containsExactlyInAnyOrder(HttpStatus.CREATED, HttpStatus.CONFLICT);
        ResponseEntity<String> loser = answers.stream()
                .filter(answer -> answer.getStatusCode() == HttpStatus.CONFLICT)
                .findFirst()
                .orElseThrow();
        JsonNode problem = body(loser);
        assertThat(problem.path("type").asString()).isEqualTo("urn:bjjeire:session-full");
        assertThat(problem.path("waitlist").asBoolean()).isTrue();
        assertThat(booked(sessionId)).isEqualTo(1);

        String loserAthlete = body(answers.stream()
                                .filter(answer -> answer.getStatusCode() == HttpStatus.CREATED)
                                .findFirst()
                                .orElseThrow())
                        .path("memberName")
                        .asString()
                        .startsWith("Aoife")
                ? "brian"
                : "aoife";
        ResponseEntity<String> waiting = joinWaitlist(sessionId, loserAthlete);
        assertThat(waiting.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(body(waiting).path("state").asString()).isEqualTo("waitlisted");
        assertThat(body(waiting).path("waitlistPosition").asInt()).isEqualTo(1);
        assertThat(booked(sessionId)).isEqualTo(1);

        ResponseEntity<String> again = book(sessionId, loserAthlete);
        assertThat(again.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(body(again).path("type").asString()).isEqualTo("urn:bjjeire:already-booked");
    }

    @Test
    @Tag("#9240")
    void shouldShowTheRuleOnTheBookingAndListTheMembersOwnBookings() {
        bookingOn();
        member("Aoife Byrne", "aoife");
        String sessionId = session(10, Duration.ofHours(18));

        JsonNode booking = body(book(sessionId, "aoife"));
        assertThat(booking.path("state").asString()).isEqualTo("booked");
        assertThat(booking.path("rule").asString()).isEqualTo("Cancel at least 12 hours before class.");

        JsonNode mine = body(get(ApiRoutes.ME_BOOKING, accountToken("aoife")));
        assertThat(mine).hasSize(1);
        assertThat(mine.get(0).path("sessionId").asString()).isEqualTo(sessionId);
        assertThat(mine.get(0).path("className").asString()).isEqualTo("Fundamentals");
        assertThat(get(ApiRoutes.ME_BOOKING, accountToken("stranger")).getBody())
                .isEqualTo("[]");
    }

    @Test
    @Tag("#9240")
    void shouldRefuseAClassWhoseBookingIsOffAndAStrangersBooking() {
        bookingOn();
        member("Aoife Byrne", "aoife");
        String off = session(10, Duration.ofHours(18), TimetableClass.BOOKING_OFF);

        ResponseEntity<String> refused = book(off, "aoife");
        assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(body(refused).path("type").asString()).isEqualTo("urn:bjjeire:booking-off");

        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(CLASS_ID)),
                Update.update("booking", TimetableClass.BOOKING_OPTIONAL),
                TimetableClass.class);
        ResponseEntity<String> stranger = book(off, "nobody");
        assertThat(stranger.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    @Tag("#9241")
    void shouldMoveTheFirstPersonWaitingInAndTellThemWhenAPlaceFreesBeforeTheCutOff() {
        bookingOn();
        member("Aoife Byrne", "aoife");
        member("Brian Kelly", "brian");
        member("Cara Walsh", "cara");
        member("Dara Nolan", "dara");
        String sessionId = session(2, Duration.ofHours(18));
        String aoife = body(book(sessionId, "aoife")).path("id").asString();
        book(sessionId, "brian");
        String cara = body(joinWaitlist(sessionId, "cara")).path("id").asString();
        String dara = body(joinWaitlist(sessionId, "dara")).path("id").asString();
        assertThat(body(get(ApiRoutes.ME_BOOKING, accountToken("dara")))
                        .get(0)
                        .path("waitlistPosition")
                        .asInt())
                .isEqualTo(2);
        mailer.reset();

        ResponseEntity<String> cancelled = cancel(aoife, "aoife");
        assertThat(cancelled.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(body(cancelled).path("state").asString()).isEqualTo("cancelled");

        List<MailMessage> mail = mailer.awaitSent(1);
        assertThat(mail.getFirst().to()).isEqualTo("cara@example.test");
        assertThat(mail.getFirst().subject()).isEqualTo("You have a place in Fundamentals");
        assertThat(awaitState(cara, Booking.BOOKED)).isTrue();
        assertThat(stored(dara).getState()).isEqualTo(Booking.WAITLISTED);
        assertThat(booked(sessionId)).isEqualTo(2);
        assertThat(body(get(ApiRoutes.ME_BOOKING, accountToken("dara")))
                        .get(0)
                        .path("waitlistPosition")
                        .asInt())
                .isEqualTo(1);
    }

    @Test
    @Tag("#9241")
    void shouldLeaveTheWaitlistAloneAfterTheCutOff() throws InterruptedException {
        bookingOn();
        member("Aoife Byrne", "aoife");
        member("Cara Walsh", "cara");
        String sessionId = session(1, Duration.ofMinutes(90));
        String aoife = body(book(sessionId, "aoife")).path("id").asString();
        String cara = body(joinWaitlist(sessionId, "cara")).path("id").asString();
        mailer.reset();

        assertThat(cancel(aoife, "aoife").getStatusCode()).isEqualTo(HttpStatus.OK);

        Thread.sleep(500);
        assertThat(stored(cara).getState()).isEqualTo(Booking.WAITLISTED);
        assertThat(booked(sessionId)).isZero();
        assertThat(mailer.sent()).noneMatch(message -> message.to().equals("cara@example.test"));
    }

    @Test
    @Tag("#9206")
    void shouldAnswerNotFoundAtALocationWhereBookingIsOff() {
        String elsewhere = new ObjectId().toHexString();
        mongoTemplate.insert(OrganisationLocation.builder()
                .id(elsewhere)
                .name("Cork")
                .timeZone("Europe/Dublin")
                .currency("EUR")
                .state(LocationState.OPEN)
                .version(0L)
                .build());
        featureFlags.evict();
        assertThat(putFeature("Gym", "allLocations").getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(putFeatureAt("Booking", elsewhere).getStatusCode()).isEqualTo(HttpStatus.OK);
        member("Aoife Byrne", "aoife");
        String sessionId = session(10, Duration.ofHours(18));

        ResponseEntity<String> refused = book(sessionId, "aoife");
        assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(mongoTemplate.findById(sessionId, ClassSession.class).getBooked())
                .isZero();
        assertThat(get(ADMIN + "/session/" + sessionId, OWNER_TOKEN).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        String aoife = accountToken("aoife");
        assertThat(List.of(
                        get(ApiRoutes.TRIAL + "?locationId=" + HERE, null),
                        post(
                                ApiRoutes.TRIAL,
                                "{\"sessionId\":\"%s\",\"name\":\"Niamh Kelly\",\"email\":\"niamh@example.test\"}"
                                        .formatted(sessionId),
                                null),
                        get(ApiRoutes.ME_BOOKING + "/rules/" + HERE, aoife),
                        get(ApiRoutes.ME_BOOKING + "/private-slot?locationId=" + HERE, aoife),
                        get(ADMIN + "/rules/" + HERE, OWNER_TOKEN),
                        get(ADMIN + "/private-slot?locationId=" + HERE, OWNER_TOKEN),
                        post(
                                ADMIN + "/private-slot",
                                "{\"locationId\":\"%s\",\"coachId\":\"%s\",\"startsAt\":\"%s\",\"durationMinutes\":60,\"price\":0}"
                                        .formatted(HERE, COACH_LOGIN_ID, FIXED_NOW.plus(Duration.ofDays(2))),
                                OWNER_TOKEN)))
                .extracting(ResponseEntity::getStatusCode)
                .containsOnly(HttpStatus.NOT_FOUND);
        assertThat(mongoTemplate.findAll(Booking.class)).isEmpty();
        assertThat(mongoTemplate.findAll(PrivateSlot.class)).isEmpty();
    }

    @Test
    @Tag("#9244")
    void shouldLetTheFrontDeskSeeTheClassListAndRefuseACoach() {
        bookingOn();
        member("Aoife Byrne", "aoife");
        String sessionId = session(10, Duration.ofHours(18));
        book(sessionId, "aoife");

        ResponseEntity<String> list = get(ADMIN + "/session/" + sessionId, FRONT_DESK_TOKEN);
        assertThat(list.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(body(list).get(0).path("memberName").asString()).isEqualTo("Aoife Byrne");
        assertThat(get(ADMIN + "/session/" + sessionId, COACH_TOKEN).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    private boolean awaitState(String bookingId, String state) {
        for (int attempt = 0; attempt < 50; attempt++) {
            if (state.equals(stored(bookingId).getState())) {
                return true;
            }
            try {
                Thread.sleep(100);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return false;
            }
        }
        return false;
    }
}
