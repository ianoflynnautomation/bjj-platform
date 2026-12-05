package com.bjjeire.api.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.product.Product;
import com.bjjeire.api.product.SizeId;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.JsonNode;

/**
 * An admin read and the holder's own read of an order show a change on the next call (#9151). The change is written
 * straight to MongoDB, so a cache filled by the first read would still serve the old status.
 */
@Tag("#9151")
class FreshOrderReadIT extends OrderIntegrationTest {
    @Test
    void shouldReturnAChangedOrderOnTheNextAdminAndAccountRead() throws Exception {
        saveAccount(ACCOUNT_TOKEN);
        Product harp = product("fresh-order", 4500, stock(SizeId.M, 5));
        String id = json(postOrder(orderJson("ignored@example.test", 0, line(harp, SizeId.M, 1)), ACCOUNT_TOKEN))
                .at("/orderId")
                .asString();

        assertThat(accountStatus(id)).isEqualTo("AWAITING_PAYMENT");
        assertThat(adminStatus(id)).isEqualTo("AWAITING_PAYMENT");

        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(id)),
                Update.update("status", OrderStatus.EXPIRED),
                MerchOrder.class);

        assertThat(accountStatus(id)).isEqualTo("EXPIRED");
        assertThat(adminStatus(id)).isEqualTo("EXPIRED");
    }

    private String accountStatus(String id) throws Exception {
        var response = accountOrder(id, ACCOUNT_TOKEN);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        return json(response).at("/status").asString();
    }

    private String adminStatus(String id) throws Exception {
        var response = adminGet("?status=AWAITING_PAYMENT");
        if (response.getStatusCode().is2xxSuccessful() && response.getBody().contains(id)) {
            return statusOf(id, json(response));
        }
        response = adminGet("?status=EXPIRED");
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        return statusOf(id, json(response));
    }

    private static String statusOf(String id, JsonNode page) {
        for (JsonNode row : page.at("/data")) {
            if (id.equals(row.at("/id").asString())) {
                return row.at("/status").asString();
            }
        }
        throw new AssertionError("order " + id + " was not on the admin page");
    }
}
