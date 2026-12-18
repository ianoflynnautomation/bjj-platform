package com.bjjeire.api.booking;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.billing.Invoice;
import com.bjjeire.api.billing.InvoiceLine;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.MailMessage;
import com.bjjeire.api.testsupport.ConnectTestSupport;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;

/** A coach's private-lesson times, booked and paid or marked to pay ({@code #9243}). */
class PrivateLessonIT extends BookingIntegrationTest {
    private static final String SLOTS = ADMIN + "/private-slot";
    private static final String MY_SLOTS = ApiRoutes.ME_BOOKING + "/private-slot";

    @Test
    @Tag("#9243")
    void shouldHoldTheTimeAndTellTheCoachAndMemberWhenBillingIsOff() {
        bookingOn();
        member("Aoife Byrne", "aoife");
        member("Brian Kelly", "brian");
        String slotId = slot(COACH_TOKEN, COACH_LOGIN_ID, 4000);

        JsonNode open = body(get(MY_SLOTS + "?locationId=" + HERE, accountToken("aoife")));
        assertThat(open).hasSize(1);
        assertThat(open.get(0).path("coachName").asString()).isEqualTo("Colm Coach");
        assertThat(open.get(0).path("price").asInt()).isEqualTo(4000);
        mailer.reset();

        ResponseEntity<String> booked = post(MY_SLOTS + "/" + slotId, "{}", accountToken("aoife"));
        assertThat(booked.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(body(booked).path("payment").asString()).isEqualTo("toPay");
        assertThat(body(booked).path("privateSlotId").asString()).isEqualTo(slotId);
        assertThat(mongoTemplate.findById(slotId, PrivateSlot.class).getState()).isEqualTo(PrivateSlot.BOOKED);

        List<MailMessage> mail = mailer.awaitSent(2);
        assertThat(mail)
                .extracting(MailMessage::to)
                .containsExactlyInAnyOrder("coach@example.test", "aoife@example.test");
        assertThat(mongoTemplate.findAll(Invoice.class)).isEmpty();

        ResponseEntity<String> second = post(MY_SLOTS + "/" + slotId, "{}", accountToken("brian"));
        assertThat(second.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(body(second).path("type").asString()).isEqualTo("urn:bjjeire:slot-taken");
        assertThat(body(get(MY_SLOTS + "?locationId=" + HERE, accountToken("brian"))))
                .isEmpty();
    }

    @Test
    @Tag("#9243")
    void shouldRaiseThePrivateLessonThroughBillingAndVoidItWhenStaffCancel() {
        ConnectTestSupport.connectCentral(mongoTemplate, "acct_private");
        bookingOn();
        assertThat(putFeature("Billing", "allLocations").getStatusCode()).isEqualTo(HttpStatus.OK);
        member("Aoife Byrne", "aoife");
        String slotId = slot(OWNER_TOKEN, COACH_LOGIN_ID, 4000);

        JsonNode booked = body(post(MY_SLOTS + "/" + slotId, "{}", accountToken("aoife")));

        assertThat(booked.path("payment").asString()).isEqualTo("invoiced");
        List<Invoice> invoices = mongoTemplate.findAll(Invoice.class);
        assertThat(invoices).hasSize(1);
        InvoiceLine line = invoices.getFirst().getLines().getFirst();
        assertThat(line.kind()).isEqualTo(InvoiceLine.PRIVATE_LESSON);
        assertThat(line.refId()).isEqualTo(booked.path("id").asString());
        assertThat(invoices.getFirst().getTotal()).isEqualTo(4000);

        ResponseEntity<String> cancelled =
                post(ADMIN + "/" + booked.path("id").asString() + "/cancel", "{}", OWNER_TOKEN);

        assertThat(cancelled.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(body(cancelled).path("payment").asString()).isEqualTo("free");
        assertThat(mongoTemplate
                        .findById(invoices.getFirst().getId(), Invoice.class)
                        .getStatus())
                .isEqualTo(Invoice.VOID);
        assertThat(mongoTemplate.findById(slotId, PrivateSlot.class).getState()).isEqualTo(PrivateSlot.OPEN);
        assertThat(mongoTemplate
                        .findById(booked.path("id").asString(), Booking.class)
                        .getPayment())
                .isEqualTo(Booking.PAY_FREE);
    }

    @Test
    @Tag("#9243")
    void shouldLetACoachManageOnlyTheirOwnSlots() {
        bookingOn();
        ResponseEntity<String> forAnother = post(SLOTS, slotJson("5af000000000000000000002", 4000), COACH_TOKEN);
        assertThat(forAnother.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        String ownersSlot = slot(OWNER_TOKEN, MANAGER_LOGIN_ID, 4000);
        ResponseEntity<String> removeOthers = restTemplate.exchange(
                SLOTS + "/" + ownersSlot, HttpMethod.DELETE, jsonEntity(null, COACH_TOKEN), String.class);
        assertThat(removeOthers.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        String own = slot(COACH_TOKEN, COACH_LOGIN_ID, 0);
        ResponseEntity<String> removeOwn = restTemplate.exchange(
                SLOTS + "/" + own, HttpMethod.DELETE, jsonEntity(null, COACH_TOKEN), String.class);
        assertThat(removeOwn.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(post(SLOTS, slotJson(COACH_LOGIN_ID, 4000), FRONT_DESK_TOKEN).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    private String slot(String token, String coachId, int price) {
        ResponseEntity<String> created = post(SLOTS, slotJson(coachId, price), token);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return body(created).path("id").asString();
    }

    private static String slotJson(String coachId, int price) {
        return "{\"locationId\":\"%s\",\"coachId\":\"%s\",\"startsAt\":\"%s\",\"durationMinutes\":60,\"price\":%d}"
                .formatted(HERE, coachId, FIXED_NOW.plus(Duration.ofDays(2)), price);
    }
}
