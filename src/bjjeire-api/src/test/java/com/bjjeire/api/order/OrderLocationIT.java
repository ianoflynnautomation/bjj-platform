package com.bjjeire.api.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.organisation.OrganisationIds;
import com.bjjeire.api.product.Product;
import com.bjjeire.api.product.ProductTestData;
import com.bjjeire.api.product.SizeId;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.ObjectMapper;

/** A product belongs to one location, and a basket cannot span two (#9050). */
class OrderLocationIT extends OrderIntegrationTest {
    private static final String LOCATIONS = ApiRoutes.ORGANISATION + "/admin/location";

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @Tag("#9050")
    void shouldSellAProductFromItsLocationAndRefuseABasketThatSpansTwo() throws Exception {
        ResponseEntity<String> created = restTemplate.postForEntity(
                ApiRoutes.PRODUCT + "/admin",
                jsonEntity(ProductTestData.createJson(
                        "location-tee", ProductTestData.sizes(ProductTestData.size("M", 4)))),
                String.class);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(objectMapper.readTree(created.getBody()).at("/locationId").asString())
                .isEqualTo(OrganisationIds.BOOTSTRAP_LOCATION);
        assertThat(objectMapper.readTree(created.getBody()).at("/currency").asString())
                .isEqualTo("EUR");

        String other = otherLocation();
        Product dublin = product("dublin-tee", 4500, stock(SizeId.M, 5));
        Product newYork = product("ny-tee", 4500, stock(SizeId.M, 5));
        stamp(dublin.getId(), OrganisationIds.BOOTSTRAP_LOCATION);
        stamp(newYork.getId(), other);

        ResponseEntity<String> catalogue = restTemplate.getForEntity(ApiRoutes.PRODUCT, String.class);
        assertThat(catalogue.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(catalogue.getBody()).contains("dublin-tee").contains(OrganisationIds.BOOTSTRAP_LOCATION);

        ResponseEntity<String> refused = restTemplate.postForEntity(
                ApiRoutes.ORDER,
                jsonEntity(
                        orderJson("guest@example.test", 0, line(dublin, SizeId.M, 1), line(newYork, SizeId.M, 1)),
                        null),
                String.class);
        assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(refused.getBody()).contains("urn:bjjeire:locations-differ");

        ResponseEntity<String> placed = restTemplate.postForEntity(
                ApiRoutes.ORDER,
                jsonEntity(orderJson("guest@example.test", 0, line(dublin, SizeId.M, 1)), null),
                String.class);
        assertThat(placed.getStatusCode().is2xxSuccessful()).isTrue();
        MerchOrder stored =
                mongoTemplate.findOne(Query.query(Criteria.where("email").is("guest@example.test")), MerchOrder.class);
        assertThat(stored.getLocationId()).isEqualTo(OrganisationIds.BOOTSTRAP_LOCATION);
    }

    private String otherLocation() throws Exception {
        String body = """
                {"name":"Second Gym","address":{"street":"2 Main Street","postcode":"10001","city":"New York","country":"US"},
                 "timeZone":"America/New_York","currency":"USD"}""";
        ResponseEntity<String> created = restTemplate.postForEntity(LOCATIONS, jsonEntity(body), String.class);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return objectMapper.readTree(created.getBody()).at("/id").asString();
    }

    private void stamp(String productId, String locationId) {
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(productId)),
                new Update()
                        .set("locationId", locationId)
                        .set("currency", locationId.equals(OrganisationIds.BOOTSTRAP_LOCATION) ? "EUR" : "USD"),
                Product.class);
    }
}
