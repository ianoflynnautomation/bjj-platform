package com.bjjeire.api.pos;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.MailMessage;
import com.bjjeire.api.membership.Membership;
import com.bjjeire.api.membership.MembershipPlan;
import java.time.Duration;
import java.util.List;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;

/** A sale to a member shows in their billing, opens what they bought, and can be mailed ({@code #9252}). */
class PosMemberSaleIT extends PosIntegrationTest {

    @Test
    @Tag("#9252")
    void shouldShowTheSaleInTheMembersBillingAndOpenTheDropIn() {
        posOn();
        String memberId = member("Aoife Byrne", "aoife@example.test");
        String dropIn = plan(MembershipPlan.DROP_IN, "Drop-in", 1500);
        String saleId = sale(memberId, "[%s]".formatted(line("dropIn", dropIn, 1)))
                .path("id")
                .asString();

        JsonNode paid = body(cash(saleId));

        ResponseEntity<String> history = get(ApiRoutes.BILLING + "/admin/member/" + memberId, OWNER_TOKEN);
        assertThat(history.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode invoices = body(history).path("invoices");
        assertThat(invoices).hasSize(1);
        assertThat(invoices.get(0).path("id").asString())
                .isEqualTo(paid.path("invoiceId").asString());
        assertThat(invoices.get(0).path("status").asString()).isEqualTo("paid");
        assertThat(invoices.get(0).path("lines").get(0).path("kind").asString()).isEqualTo("sale");
        assertThat(body(history).path("payments").get(0).path("method").asString())
                .isEqualTo("cash");

        Awaitility.await()
                .atMost(Duration.ofSeconds(10))
                .until(() -> mongoTemplate.exists(
                        Query.query(Criteria.where("memberId")
                                .is(memberId)
                                .and("planId")
                                .is(dropIn)),
                        Membership.class));
        Membership membership =
                mongoTemplate.findOne(Query.query(Criteria.where("memberId").is(memberId)), Membership.class);
        assertThat(membership.getState()).isEqualTo(Membership.ACTIVE);
        assertThat(membership.getBillingMode()).isEqualTo(Membership.MANUAL);
        assertThat(membership.getNextBillingOn()).isNull();
        assertThat(membership.getSoldAtLocationId()).isEqualTo(HERE);
        assertThat(membership.getId())
                .isEqualTo(paid.path("lines").get(0).path("membershipId").asString());
    }

    @Test
    @Tag("#9252")
    void shouldMailAReceiptToThePayerOrToAnEmailTyped() {
        posOn();
        // The mother pays for Aoife: the receipt goes to whoever pays, not the member.
        String memberId = member("Aoife Byrne", "aoife@example.test", "mam@example.test", HERE);
        String water = item("Water", 200, 1350);
        String saleId = sale(memberId, "[%s]".formatted(line("other", water, 2)))
                .path("id")
                .asString();
        ResponseEntity<String> early = post(ADMIN + "/sale/" + saleId + "/receipt", "{}", FRONT_DESK_TOKEN);
        assertThat(early.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        cash(saleId);
        mailer.reset();

        ResponseEntity<String> sent = post(ADMIN + "/sale/" + saleId + "/receipt", "{}", FRONT_DESK_TOKEN);

        assertThat(sent.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(body(sent).path("receiptSentAt").isMissingNode()).isFalse();
        List<MailMessage> mail = mailer.awaitSent(1);
        assertThat(mail.getFirst().to()).isEqualTo("mam@example.test");
        assertThat(mail.getFirst().body())
                .contains("2 × Water")
                .contains("4.00")
                .contains("cash");

        String walkIn =
                sale(null, "[%s]".formatted(line("other", water, 1))).path("id").asString();
        cash(walkIn);
        mailer.reset();
        assertThat(post(ADMIN + "/sale/" + walkIn + "/receipt", "{}", FRONT_DESK_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(post(
                                ADMIN + "/sale/" + walkIn + "/receipt",
                                "{\"email\":\"visitor@example.test\"}",
                                FRONT_DESK_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(mailer.awaitSent(1).getFirst().to()).isEqualTo("visitor@example.test");
    }
}
