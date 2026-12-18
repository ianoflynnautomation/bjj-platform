package com.bjjeire.api.booking;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.attendance.Attendance;
import com.bjjeire.api.billing.Invoice;
import com.bjjeire.api.billing.InvoiceLine;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.MailMessage;
import com.bjjeire.api.membership.Membership;
import com.bjjeire.api.testsupport.ConnectTestSupport;
import com.bjjeire.api.timetable.ClassSession;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;

/**
 * No-shows when a class ends ({@code #9222}), a cancelled class (FR-045), and the owner's late rule applied to stored
 * bookings and the ledger ({@code #9242}; the rule itself is {@code LateRulesTest}).
 */
class NoShowIT extends BookingIntegrationTest {

    @Test
    @Tag("#9222")
    void shouldRecordANoShowForABookedMemberWithoutACheckInWhenTheClassEnds() {
        bookingOn();
        saveRules("useCredit", 0);
        String aoife = member("Aoife Byrne", "aoife");
        String brian = member("Brian Kelly", "brian");
        String aoifePack = classPack(aoife, 5);
        String brianPack = classPack(brian, 5);
        String sessionId = session(10, Duration.ofHours(18));
        String aoifeBooking = body(book(sessionId, "aoife")).path("id").asString();
        String brianBooking = body(book(sessionId, "brian")).path("id").asString();
        assertThat(classesLeft(aoifePack)).isEqualTo(4);
        checkedIn(aoife, sessionId);
        Instant ended = mongoTemplate.findById(sessionId, ClassSession.class).getEndsAt();

        bookingSweep.runAt(ended.minus(Duration.ofMinutes(1)));
        assertThat(stored(brianBooking).getState()).isEqualTo(Booking.BOOKED);

        bookingSweep.runAt(ended.plus(Duration.ofMinutes(5)));
        bookingSweep.runAt(ended.plus(Duration.ofMinutes(10)));

        assertThat(stored(aoifeBooking).getState()).isEqualTo(Booking.ATTENDED);
        assertThat(stored(brianBooking).getState()).isEqualTo(Booking.NO_SHOW);
        assertThat(classesLeft(aoifePack)).isEqualTo(4);
        assertThat(classesLeft(brianPack)).isEqualTo(4);
    }

    @Test
    @Tag("#9222")
    void shouldGiveTheCreditBackForANoShowUnderTheNoneRule() {
        bookingOn();
        String brian = member("Brian Kelly", "brian");
        String pack = classPack(brian, 5);
        String sessionId = session(10, Duration.ofHours(18));
        String booking = body(book(sessionId, "brian")).path("id").asString();
        Instant ended = mongoTemplate.findById(sessionId, ClassSession.class).getEndsAt();

        bookingSweep.runAt(ended.plus(Duration.ofMinutes(5)));
        bookingSweep.runAt(ended.plus(Duration.ofMinutes(6)));

        assertThat(stored(booking).getState()).isEqualTo(Booking.NO_SHOW);
        assertThat(classesLeft(pack)).isEqualTo(5);
    }

    @Test
    @Tag("#9222")
    void shouldTellEveryBookedMemberReturnCreditsAndRecordNoNoShowsWhenAClassIsCancelled() {
        bookingOn();
        saveRules("useCredit", 0);
        String aoife = member("Aoife Byrne", "aoife");
        member("Brian Kelly", "brian");
        member("Cara Walsh", "cara");
        String pack = classPack(aoife, 5);
        String sessionId = session(2, Duration.ofHours(18));
        String aoifeBooking = body(book(sessionId, "aoife")).path("id").asString();
        String brianBooking = body(book(sessionId, "brian")).path("id").asString();
        String caraWaiting = body(joinWaitlist(sessionId, "cara")).path("id").asString();
        mailer.reset();

        ResponseEntity<String> cancelled =
                post(ApiRoutes.TIMETABLE + "/admin/session/" + sessionId + "/cancel", "{\"version\":0}", OWNER_TOKEN);
        assertThat(cancelled.getStatusCode()).isEqualTo(HttpStatus.OK);

        List<MailMessage> mail = mailer.awaitSent(3);
        assertThat(mail)
                .extracting(MailMessage::to)
                .containsExactlyInAnyOrder("aoife@example.test", "brian@example.test", "cara@example.test");
        assertThat(mail).allMatch(message -> message.subject().equals("Fundamentals is cancelled"));
        assertThat(stored(aoifeBooking).getState()).isEqualTo(Booking.CANCELLED);
        assertThat(stored(brianBooking).getState()).isEqualTo(Booking.CANCELLED);
        assertThat(stored(caraWaiting).getState()).isEqualTo(Booking.CANCELLED);
        assertThat(classesLeft(pack)).isEqualTo(5);

        Instant ended = mongoTemplate.findById(sessionId, ClassSession.class).getEndsAt();
        bookingSweep.runAt(ended.plus(Duration.ofMinutes(5)));
        assertThat(mongoTemplate.findAll(Booking.class)).noneMatch(b -> Booking.NO_SHOW.equals(b.getState()));
    }

    @Test
    @Tag("#9242")
    void shouldRaiseTheLateFeeThroughBillingWhenAMemberCancelsInsideTheWindow() {
        ConnectTestSupport.connectCentral(mongoTemplate, "acct_booking");
        bookingOn();
        assertThat(putFeature("Billing", "allLocations").getStatusCode()).isEqualTo(HttpStatus.OK);
        saveRules("fee", 750);
        member("Brian Kelly", "brian");
        String sessionId = session(10, Duration.ofHours(3));
        JsonNode booked = body(book(sessionId, "brian"));
        assertThat(booked.path("rule").asString())
                .isEqualTo("Cancel at least 12 hours before class. A later cancellation or a no-show costs EUR 7.50.");

        JsonNode cancelled = body(cancel(booked.path("id").asString(), "brian"));

        assertThat(cancelled.path("state").asString()).isEqualTo("lateCancelled");
        assertThat(cancelled.path("fee").asInt()).isEqualTo(750);
        List<Invoice> invoices = mongoTemplate.findAll(Invoice.class);
        assertThat(invoices).hasSize(1);
        InvoiceLine line = invoices.getFirst().getLines().getFirst();
        assertThat(line.kind()).isEqualTo(InvoiceLine.LATE_FEE);
        assertThat(line.refId()).isEqualTo(booked.path("id").asString());
        assertThat(invoices.getFirst().getTotal()).isEqualTo(750);
        assertThat(invoices.getFirst().getStatus()).isEqualTo(Invoice.OPEN);
        assertThat(stored(booked.path("id").asString()).getFeeInvoiceId())
                .isEqualTo(invoices.getFirst().getId());
        assertThat(booked(sessionId)).isZero();
    }

    @Test
    @Tag("#9242")
    void shouldRecordTheLateFeeToCollectByHandWhileBillingIsOff() {
        bookingOn();
        saveRules("fee", 750);
        member("Brian Kelly", "brian");
        String sessionId = session(10, Duration.ofHours(3));
        String bookingId = body(book(sessionId, "brian")).path("id").asString();

        JsonNode cancelled = body(cancel(bookingId, "brian"));

        assertThat(cancelled.path("fee").asInt()).isEqualTo(750);
        assertThat(stored(bookingId).getFeeInvoiceId()).isNull();
        assertThat(mongoTemplate.findAll(Invoice.class)).isEmpty();
    }

    @Test
    @Tag("#9242")
    void shouldLetOnlyAnOwnerOrManagerChangeTheRules() {
        bookingOn();
        ResponseEntity<String> desk = put(
                ADMIN + "/rules/" + HERE,
                "{\"cancelWindowHours\":12,\"lateRule\":\"none\",\"lateFee\":0,\"waitlistCutOffHours\":2,"
                        + "\"trialLimit\":1,\"version\":0}",
                FRONT_DESK_TOKEN);
        assertThat(desk.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        ResponseEntity<String> unknown = put(
                ADMIN + "/rules/" + HERE,
                "{\"cancelWindowHours\":12,\"lateRule\":\"sometimes\",\"lateFee\":0,\"waitlistCutOffHours\":2,"
                        + "\"trialLimit\":1,\"version\":0}",
                MANAGER_TOKEN);
        assertThat(unknown.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(unknown.getBody()).contains("\"field\":\"LateRule\"");
    }

    private void saveRules(String lateRule, int lateFee) {
        long version =
                body(get(ADMIN + "/rules/" + HERE, OWNER_TOKEN)).path("version").asLong();
        ResponseEntity<String> saved = put(
                ADMIN + "/rules/" + HERE,
                "{\"cancelWindowHours\":12,\"lateRule\":\"%s\",\"lateFee\":%d,\"waitlistCutOffHours\":2,"
                                .formatted(lateRule, lateFee)
                        + "\"trialLimit\":1,\"version\":%d}".formatted(version),
                OWNER_TOKEN);
        assertThat(saved.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    private void checkedIn(String memberId, String sessionId) {
        mongoTemplate.insert(Attendance.builder()
                .id(new ObjectId().toHexString())
                .memberId(memberId)
                .sessionId(sessionId)
                .locationId(HERE)
                .at(FIXED_NOW.plus(Duration.ofHours(18)))
                .method(Attendance.KIOSK)
                .build());
    }

    private int classesLeft(String membershipId) {
        return mongoTemplate.findById(membershipId, Membership.class).getClassesLeft();
    }
}
