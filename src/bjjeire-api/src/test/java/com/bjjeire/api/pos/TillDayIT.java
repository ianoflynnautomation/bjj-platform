package com.bjjeire.api.pos;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.common.ApiRoutes;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;

/** Closing the till against the day's sales, refunds and the cash counted ({@code #9253}). */
class TillDayIT extends PosIntegrationTest {
    private static final String TILL = ADMIN + "/till-day";

    @Test
    @Tag("#9253")
    void shouldCloseTheTillWithCardAndCashTotalsRefundsAndTheCashDifference() {
        posOn();
        String water = item("Water", 200, 0);
        String rashGuard = rashGuard(3000, 5);
        String readerId = reader();
        String cashSale =
                sale(null, "[%s]".formatted(line("other", water, 5))).path("id").asString();
        String cashPayment = body(cash(cashSale)).path("paymentId").asString();
        String cardSale = sale(null, "[%s]".formatted(productLine(rashGuard, 1)))
                .path("id")
                .asString();
        String cardPayment = body(card(cardSale, readerId)).path("paymentId").asString();

        JsonNode waiting = till();
        ResponseEntity<String> tooSoon = close(waiting, 0, 1000, MANAGER_TOKEN);
        assertThat(tooSoon.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        readerPaid(cardPayment);
        awaitSale(cardSale, "completed");
        ResponseEntity<String> refunded = post(
                ApiRoutes.BILLING + "/admin/payment/" + cashPayment + "/refund",
                "{\"amount\":200,\"reason\":\"Changed their mind\"}",
                OWNER_TOKEN);
        assertThat(refunded.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        JsonNode open = till();
        assertThat(open.path("state").asString()).isEqualTo("open");
        assertThat(open.path("cashTotal").asInt()).isEqualTo(1000);
        assertThat(open.path("cardTotal").asInt()).isEqualTo(3000);
        assertThat(open.path("refunds").asInt()).isEqualTo(200);
        assertThat(open.path("cashRefunds").asInt()).isEqualTo(200);
        assertThat(open.path("salesCount").asInt()).isEqualTo(2);

        assertThat(close(open, 5000, 5750, FRONT_DESK_TOKEN).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        ResponseEntity<String> closed = close(open, 5000, 5750, MANAGER_TOKEN);

        assertThat(closed.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode day = body(closed);
        assertThat(day.path("state").asString()).isEqualTo("closed");
        assertThat(day.path("openingFloat").asInt()).isEqualTo(5000);
        assertThat(day.path("expectedCash").asInt()).isEqualTo(5800);
        assertThat(day.path("cashCounted").asInt()).isEqualTo(5750);
        assertThat(day.path("difference").asInt()).isEqualTo(-50);
        assertThat(day.path("closedAt").isMissingNode()).isFalse();
        assertThat(till().path("difference").asInt()).isEqualTo(-50);

        ResponseEntity<String> afterClose =
                startSale(null, "[%s]".formatted(line("other", water, 1)), FRONT_DESK_TOKEN);
        assertThat(afterClose.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(body(afterClose).path("type").asString()).isEqualTo("urn:bjjeire:till-closed");
        assertThat(close(day, 5000, 5750, MANAGER_TOKEN).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    @Tag("#9253")
    void shouldRefuseToCloseWhileASaleIsLeftOpen() {
        posOn();
        String water = item("Water", 200, 0);
        sale(null, "[%s]".formatted(line("other", water, 1)));

        ResponseEntity<String> refused = close(till(), 0, 0, MANAGER_TOKEN);

        assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    @Tag("#9253")
    void shouldRefuseACloseReadBeforeASaleAndWithdrawASaleStoredAsTheTillClosed() {
        posOn();
        String water = item("Water", 200, 0);
        String first =
                sale(null, "[%s]".formatted(line("other", water, 1))).path("id").asString();
        assertThat(cash(first).getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode readBefore = till();
        // A sale starts and is cancelled after the manager read the till: the close they send would miss it.
        String second =
                sale(null, "[%s]".formatted(line("other", water, 1))).path("id").asString();
        assertThat(post(ADMIN + "/sale/" + second + "/cancel", "{}", FRONT_DESK_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.OK);

        assertThat(close(readBefore, 0, 200, MANAGER_TOKEN).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        JsonNode current = till();
        assertThat(close(current, 0, 200, MANAGER_TOKEN).getStatusCode()).isEqualTo(HttpStatus.OK);

        // A sale stored after the close won is not confirmed, so the sale is withdrawn (PosServiceImpl.open).
        assertThat(tillDays.confirmSale(current.path("id").asString())).isFalse();
    }

    @Autowired
    private TillDays tillDays;

    private JsonNode till() {
        ResponseEntity<String> read = get(TILL + "?locationId=" + HERE, MANAGER_TOKEN);
        assertThat(read.getStatusCode()).isEqualTo(HttpStatus.OK);
        return body(read);
    }

    private ResponseEntity<String> close(JsonNode day, int openingFloat, int counted, String token) {
        return post(
                TILL + "/" + day.path("id").asString() + "/close",
                "{\"openingFloat\":%d,\"cashCounted\":%d,\"version\":%d}"
                        .formatted(openingFloat, counted, day.path("version").asLong()),
                token);
    }
}
