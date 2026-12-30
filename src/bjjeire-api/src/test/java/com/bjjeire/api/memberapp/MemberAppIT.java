package com.bjjeire.api.memberapp;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.belt.BeltRank;
import com.bjjeire.api.belt.BeltSystem;
import com.bjjeire.api.belt.Promotion;
import com.bjjeire.api.belt.PromotionRecorded;
import com.bjjeire.api.billing.Payment;
import com.bjjeire.api.billing.PaymentFailed;
import com.bjjeire.api.booking.BookingIntegrationTest;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.MailMessage;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.support.TransactionOperations;
import tools.jackson.databind.JsonNode;

/** Phone notices and one athlete identity across organisations ({@code #9271}, {@code #9272}). */
class MemberAppIT extends BookingIntegrationTest {
    private static final String ENDPOINT = "https://push.example/phone";

    @Autowired
    private ApplicationEventPublisher events;

    @Autowired
    private TransactionOperations transactions;

    @Test
    @Tag("#9272")
    void shouldPushWhenABookingIsConfirmed() {
        appOn();
        member("Aoife Byrne", "aoife");
        subscribe("aoife");

        assertThat(book(session(4, Duration.ofHours(18)), "aoife").getStatusCode())
                .isEqualTo(HttpStatus.CREATED);

        assertThat(pushTransport.await(1).getFirst().payload()).contains("\"kind\":\"booking\"");
        assertThat(memberAppMail()).isEmpty();
    }

    @Test
    @Tag("#9272")
    void shouldPushWhenAWaitlistPlaceOpensAndStillSendTheBookingMail() {
        appOn();
        member("Aoife Byrne", "aoife");
        member("Cara Walsh", "cara");
        subscribe("cara");
        String sessionId = session(1, Duration.ofHours(18));
        String aoife = body(book(sessionId, "aoife")).path("id").asString();
        assertThat(joinWaitlist(sessionId, "cara").getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(mailer.awaitSent(1).getFirst().subject()).isEqualTo("Your booking is confirmed");
        mailer.reset();
        pushTransport.reset();

        assertThat(cancel(aoife, "aoife").getStatusCode()).isEqualTo(HttpStatus.OK);

        assertThat(pushTransport.await(1).getFirst().payload()).contains("\"kind\":\"waitlist\"");
        assertThat(mailer.awaitSent(1).getFirst().subject()).isEqualTo("You have a place in Fundamentals");
        assertThat(memberAppMail()).isEmpty();
    }

    @Test
    @Tag("#9272")
    void shouldPushWhenAPaymentFailsAndWhenAPromotionIsRecorded() {
        appOn();
        String memberId = member("Aoife Byrne", "aoife");
        subscribe("aoife");
        String paymentId = new ObjectId().toHexString();
        mongoTemplate.insert(Payment.builder()
                .id(paymentId)
                .memberId(memberId)
                .locationId(HERE)
                .amount(4500)
                .currency("eur")
                .status(Payment.FAILED)
                .build());
        publish(new PaymentFailed(paymentId));
        assertThat(pushTransport.await(1).getFirst().payload()).contains("\"kind\":\"payment\"");

        pushTransport.reset();
        String promotionId = new ObjectId().toHexString();
        mongoTemplate.insert(Promotion.builder()
                .id(promotionId)
                .memberId(memberId)
                .locationId(HERE)
                .toRank("Blue")
                .toStripes(1)
                .on(LocalDate.of(2026, 6, 1))
                .source(Promotion.COACH)
                .build());
        publish(new PromotionRecorded(promotionId));
        assertThat(pushTransport.await(1).getFirst().payload()).contains("\"kind\":\"promotion\"");
        assertThat(memberAppMail()).isEmpty();
    }

    @Test
    @Tag("#9272")
    void shouldNameTheRankAndStripeInThePromotionNotice() {
        appOn();
        String memberId = member("Aoife Byrne", "aoife");
        String systemId = new ObjectId().toHexString();
        mongoTemplate.insert(BeltSystem.builder()
                .id(systemId)
                .name("Adult belts")
                .ranks(List.of(new BeltRank("white", "White", "#ffffff", 4, 1)))
                .build());
        String promotionId = new ObjectId().toHexString();
        mongoTemplate.insert(Promotion.builder()
                .id(promotionId)
                .memberId(memberId)
                .beltSystemId(systemId)
                .locationId(HERE)
                .fromRank("white")
                .toRank("white")
                .toStripes(1)
                .on(LocalDate.of(2026, 6, 1))
                .source(Promotion.COACH)
                .build());

        publish(new PromotionRecorded(promotionId));

        assertThat(mailer.awaitSent(1).getFirst().body()).startsWith("Your promotion to White, 1 stripe was recorded.");
    }

    @Test
    @Tag("#9272")
    void shouldEmailWhenThereIsNoSubscriptionAndWhenPushFails() {
        appOn();
        member("Aoife Byrne", "aoife");

        assertThat(book(session(4, Duration.ofHours(18)), "aoife").getStatusCode())
                .isEqualTo(HttpStatus.CREATED);

        assertThat(pushTransport.sent()).isEmpty();
        assertThat(mailer.awaitSent(1).getFirst().subject()).isEqualTo("Your booking is confirmed");

        mailer.reset();
        subscribe("aoife");
        pushTransport.failNext();
        assertThat(book(session(4, Duration.ofHours(20)), "aoife").getStatusCode())
                .isEqualTo(HttpStatus.CREATED);
        assertThat(mailer.awaitSent(1).getFirst().subject()).isEqualTo("Your booking is confirmed");
        assertThat(pushTransport.sent()).isEmpty();
    }

    @Test
    @Tag("#9272")
    void shouldRespectPerKindSwitches() {
        appOn();
        member("Aoife Byrne", "aoife");
        String id = subscribe("aoife");
        assertThat(put(ApiRoutes.ME_PUSH + "/" + id + "/kinds", kinds(false, true, true, true), accountToken("aoife"))
                        .getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(put(ApiRoutes.ME_NOTIFICATION_KINDS, kinds(false, true, true, true), accountToken("aoife"))
                        .getStatusCode())
                .isEqualTo(HttpStatus.OK);

        assertThat(book(session(4, Duration.ofHours(18)), "aoife").getStatusCode())
                .isEqualTo(HttpStatus.CREATED);

        pause();
        assertThat(pushTransport.sent()).isEmpty();
        assertThat(memberAppMail()).isEmpty();
    }

    @Test
    @Tag("#9272")
    void shouldEmailNothingForAKindTurnedOffWhenThereIsNoPhone() {
        appOn();
        String memberId = member("Aoife Byrne", "aoife");
        assertThat(put(ApiRoutes.ME_NOTIFICATION_KINDS, kinds(true, true, false, true), accountToken("aoife"))
                        .getStatusCode())
                .isEqualTo(HttpStatus.OK);
        String paymentId = new ObjectId().toHexString();
        mongoTemplate.insert(Payment.builder()
                .id(paymentId)
                .memberId(memberId)
                .locationId(HERE)
                .status(Payment.FAILED)
                .build());
        publish(new PaymentFailed(paymentId));

        pause();
        assertThat(pushTransport.sent()).isEmpty();
        assertThat(memberAppMail()).isEmpty();
    }

    @Test
    @Tag("#9272")
    void shouldSendANoticeOnlyOnce() {
        appOn();
        String memberId = member("Aoife Byrne", "aoife");
        subscribe("aoife");
        String paymentId = new ObjectId().toHexString();
        mongoTemplate.insert(Payment.builder()
                .id(paymentId)
                .memberId(memberId)
                .locationId(HERE)
                .status(Payment.FAILED)
                .build());
        publish(new PaymentFailed(paymentId));
        publish(new PaymentFailed(paymentId));

        assertThat(pushTransport.await(1)).hasSize(1);
        pause();
        assertThat(pushTransport.sent()).hasSize(1);
    }

    @Test
    @Tag("#9272")
    void shouldStayQuietWhileTheMemberAppIsOff() {
        bookingOn();
        member("Aoife Byrne", "aoife");

        assertThat(book(session(4, Duration.ofHours(18)), "aoife").getStatusCode())
                .isEqualTo(HttpStatus.CREATED);

        pause();
        assertThat(pushTransport.sent()).isEmpty();
        assertThat(memberAppMail()).isEmpty();
        assertThat(post(ApiRoutes.ME_PUSH, subscriptionBody(), accountToken("aoife"))
                        .getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    @Tag("#9271")
    void shouldUseOneAthleteIdentityAndListBothOrganisations() {
        appOn();
        member("Aoife Byrne", "aoife");
        athleteOrganisations.set(
                "aoife",
                java.util.List.of(new AthleteOrganisation(
                        "other-gym", "Other Gym", "https://other.example", "https://other.example/logo.png")));

        JsonNode mine = body(get(ApiRoutes.ME_ORGANISATIONS, accountToken("aoife")));
        assertThat(mine.path("athleteId").asString()).isEqualTo("aoife");
        assertThat(mine.path("organisations")).hasSize(2);
        JsonNode current = mine.path("organisations").get(0);
        assertThat(current.path("id").asString()).isEqualTo("bjjeire");
        assertThat(current.path("name").asString()).isEqualTo("Test Organisation");
        assertThat(current.path("current").asBoolean()).isTrue();
        JsonNode other = mine.path("organisations").get(1);
        assertThat(other.path("id").asString()).isEqualTo("other-gym");
        assertThat(other.path("current").asBoolean()).isFalse();

        member("Brian Kelly", "brian");
        JsonNode brians = body(get(ApiRoutes.ME_ORGANISATIONS, accountToken("brian")));
        assertThat(brians.path("athleteId").asString()).isEqualTo("brian");
        assertThat(brians.path("organisations")).hasSize(1);
        assertThat(get(ApiRoutes.ME_ORGANISATIONS, null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    private void appOn() {
        bookingOn();
        assertThat(putFeature("MemberApp", "allLocations").getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    private String subscribe(String athleteId) {
        ResponseEntity<String> response = post(ApiRoutes.ME_PUSH, subscriptionBody(), accountToken(athleteId));
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return body(response).path("id").asString();
    }

    private static String subscriptionBody() {
        return "{\"endpoint\":\"" + ENDPOINT + "\",\"keys\":{\"p256dh\":\"key\",\"auth\":\"auth\"}}";
    }

    private static String kinds(boolean booking, boolean waitlist, boolean payment, boolean promotion) {
        return "{\"booking\":%s,\"waitlist\":%s,\"payment\":%s,\"promotion\":%s}"
                .formatted(booking, waitlist, payment, promotion);
    }

    private void publish(Object event) {
        transactions.executeWithoutResult(status -> events.publishEvent(event));
    }

    private java.util.List<MailMessage> memberAppMail() {
        return mailer.sent().stream()
                .filter(message -> message.subject().equals("Your booking is confirmed")
                        || message.subject().equals("A place opened for you")
                        || message.subject().equals("A payment did not go through")
                        || message.subject().equals("Your promotion was recorded"))
                .toList();
    }

    /** Listeners are asynchronous. A quiet result has to be given time to stay quiet. */
    private static void pause() {
        try {
            Thread.sleep(400);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }
}
