package com.bjjeire.api.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.account.Account;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.product.Product;
import com.bjjeire.api.product.SizeId;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;

/**
 * Guest orders link to an account at read time by its verified email, with nothing to claim (accounts User Story 3,
 * data-model § "Linked orders"). The verified email is the token's {@code email} claim (research R3).
 */
class GuestOrderLinkIT extends OrderIntegrationTest {
    private static final String HOLDER = "returning-shopper";

    @Test
    @Tag("#7012")
    void shouldListGuestOrdersUnderTheVerifiedEmailIncludingThosePlacedBeforeTheAccountExisted() {
        Product harp = product("linked", 4500, stock(SizeId.M, 9));
        String token = accountTokenWithEmail(HOLDER, "shopper@example.ie");
        MerchOrder before = confirmedOrder("shopper@example.ie", harp, SizeId.M, 1);
        saveAccount(token);
        MerchOrder after = confirmedOrder("shopper@example.ie", harp, SizeId.M, 2);
        MerchOrder someoneElse = confirmedOrder("someone-else@example.ie", harp, SizeId.M, 1);
        MerchOrder released = confirmedOrder("shopper@example.ie", harp, SizeId.M, 1);
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(released.getId())),
                Update.update("releasedAt", FIXED_NOW),
                MerchOrder.class);

        assertThat(listedIds(token)).containsExactlyInAnyOrder(before.getId(), after.getId());
        assertThat(accountOrder(before.getId(), token).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(json(accountOrder(after.getId(), token)).at("/totalCents").asInt())
                .isEqualTo(9000);
        assertThat(accountOrder(someoneElse.getId(), token).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(accountOrder(released.getId(), token).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        // An unpaid guest order under the email can be paid again from the account, on the same Stripe page.
        JsonNode unpaid = json(postOrder(orderJson("shopper@example.ie", 0, line(harp, SizeId.M, 1))));
        ResponseEntity<String> resumed =
                resumeAccountCheckout(unpaid.at("/orderId").asString(), token);
        assertThat(resumed.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(json(resumed).at("/checkoutUrl").asString())
                .isEqualTo(unpaid.at("/checkoutUrl").asString());
    }

    @Test
    @Tag("#7013")
    void shouldListOnlyOwnedOrdersAndSayTheEmailIsUnverifiedWhenTheTokenHasNoEmail() {
        Product harp = product("unverified", 4500, stock(SizeId.M, 9));
        String withEmail = accountTokenWithEmail(HOLDER, "shopper@example.ie");
        String withoutEmail = accountTokenWithEmail(HOLDER, null);
        saveAccount(withEmail);
        MerchOrder guest = confirmedOrder("shopper@example.ie", harp, SizeId.M, 1);
        String owned = json(postOrder(orderJson("typed@example.ie", 0, line(harp, SizeId.M, 1)), withoutEmail))
                .at("/orderId")
                .asString();

        assertThat(listedIds(withoutEmail)).containsExactly(owned);
        assertThat(accountOrder(owned, withoutEmail).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(accountOrder(guest.getId(), withoutEmail).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        JsonNode me = json(account(withoutEmail));
        // Null fields are left out of the body, as everywhere.
        assertThat(me.at("/email").isMissingNode() || me.at("/email").isNull()).isTrue();
        assertThat(me.at("/emailVerified").asBoolean()).isFalse();
        // The stored email follows the claim: no guest order can link through an email the token no longer vouches for.
        assertThat(storedAccount(HOLDER).getEmail()).isNull();
        assertThat(json(account(withEmail)).at("/emailVerified").asBoolean()).isTrue();
    }

    @Test
    @Tag("#7014")
    void shouldMatchIgnoringLetterCaseAndSurroundingSpacesButNotDotsOrPlusTags() {
        Product harp = product("matched", 4500, stock(SizeId.M, 9));
        String token = accountTokenWithEmail(HOLDER, " NEW.Person@Example.ie ");
        saveAccount(token);
        MerchOrder sameAddress = confirmedOrder("new.person@example.ie", harp, SizeId.M, 1);
        MerchOrder typedInCapitals = confirmedOrder("New.Person@EXAMPLE.IE", harp, SizeId.M, 1);
        MerchOrder withoutDot = confirmedOrder("newperson@example.ie", harp, SizeId.M, 1);
        MerchOrder plusTagged = confirmedOrder("new.person+x@example.ie", harp, SizeId.M, 1);

        assertThat(listedIds(token)).containsExactlyInAnyOrder(sameAddress.getId(), typedInCapitals.getId());
        assertThat(accountOrder(typedInCapitals.getId(), token).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(accountOrder(withoutDot.getId(), token).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(accountOrder(plusTagged.getId(), token).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(storedAccount(HOLDER).getEmail()).isEqualTo("new.person@example.ie");
        assertThat(json(account(token)).at("/email").asString()).isEqualTo("new.person@example.ie");
    }

    @Test
    @Tag("#7015")
    void shouldKeepOwnedOrdersAndFollowTheNewEmailForGuestOrdersAfterTheEmailChanges() {
        Product harp = product("moved", 4500, stock(SizeId.M, 9));
        String oldEmail = accountTokenWithEmail(HOLDER, "old@example.ie");
        String newEmail = accountTokenWithEmail(HOLDER, "new@example.ie");
        saveAccount(oldEmail);
        String owned = json(postOrder(orderJson("old@example.ie", 0, line(harp, SizeId.M, 1)), oldEmail))
                .at("/orderId")
                .asString();
        MerchOrder oldGuest = confirmedOrder("old@example.ie", harp, SizeId.M, 1);
        MerchOrder newGuest = confirmedOrder("new@example.ie", harp, SizeId.M, 1);
        assertThat(listedIds(oldEmail)).containsExactlyInAnyOrder(owned, oldGuest.getId());

        // The holder signs in after the sign-in service verified the new address.
        List<String> listed = listedIds(newEmail);

        assertThat(listed).containsExactlyInAnyOrder(owned, newGuest.getId());
        assertThat(storedAccount(HOLDER).getEmail()).isEqualTo("new@example.ie");
        assertThat(accountOrder(owned, newEmail).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(accountOrder(newGuest.getId(), newEmail).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(accountOrder(oldGuest.getId(), newEmail).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    private List<String> listedIds(String token) {
        ResponseEntity<String> listed = accountOrders(token);
        assertThat(listed.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode data = json(listed).at("/data");
        List<String> ids = new ArrayList<>();
        data.forEach(order -> ids.add(order.at("/id").asString()));
        assertThat(json(listed).at("/pagination/totalItems").asInt()).isEqualTo(ids.size());
        return ids;
    }

    private ResponseEntity<String> account(String token) {
        return restTemplate.exchange(ApiRoutes.ACCOUNT + "/me", HttpMethod.GET, jsonEntity(null, token), String.class);
    }

    private Account storedAccount(String subject) {
        return mongoTemplate.findOne(Query.query(Criteria.where("subject").is(subject)), Account.class);
    }
}
