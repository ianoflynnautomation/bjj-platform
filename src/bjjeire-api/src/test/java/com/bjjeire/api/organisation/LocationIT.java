package com.bjjeire.api.organisation;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.competition.Competition;
import com.bjjeire.api.competition.CompetitionStatus;
import com.bjjeire.api.competition.CompetitionTestData;
import com.bjjeire.api.order.MerchOrder;
import com.bjjeire.api.order.OrderStatus;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import java.time.LocalDate;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Organisation settings and locations, through the API (#9110, #9112). */
class LocationIT extends MongoIntegrationTest {
    private static final String LOCATIONS = ApiRoutes.ORGANISATION + "/admin/location";

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @Tag("#9110")
    void shouldAddEditAndListALocationAndRefuseABadAddress() throws Exception {
        ResponseEntity<String> created = create(locationJson("Dublin Gym", "ie", "Europe/Dublin", "eur"));

        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        JsonNode location = objectMapper.readTree(created.getBody());
        assertThat(location.at("/name").asString()).isEqualTo("Dublin Gym");
        assertThat(location.at("/address/country").asString()).isEqualTo("IE");
        assertThat(location.at("/timeZone").asString()).isEqualTo("Europe/Dublin");
        assertThat(location.at("/currency").asString()).isEqualTo("EUR");
        assertThat(location.at("/state").asString()).isEqualTo("OPEN");
        String id = location.at("/id").asString();
        assertThat(created.getHeaders().getLocation()).hasToString(LOCATIONS + "/" + id);

        JsonNode listed = objectMapper.readTree(get(LOCATIONS).getBody());
        assertThat(listed.at("/data").toString()).contains("Dublin Gym");

        String edited =
                locationJson("Dublin Gym North", "IE", "Europe/Dublin", "EUR").replaceFirst("\\{", "{\"version\": 0,");
        ResponseEntity<String> updated =
                restTemplate.exchange(LOCATIONS + "/" + id, HttpMethod.PUT, jsonEntity(edited), String.class);
        assertThat(updated.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(objectMapper.readTree(updated.getBody()).at("/name").asString())
                .isEqualTo("Dublin Gym North");

        assertThat(create(locationJson("Dublin Gym North", "IE", "Europe/Dublin", "EUR"))
                        .getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
        ResponseEntity<String> duplicate = create(locationJson("dublin gym north", "IE", "Europe/Dublin", "EUR"));
        assertThat(duplicate.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(duplicate.getBody()).contains("urn:bjjeire:conflict");

        assertField(locationJson("Bad Country", "XX", "Europe/Dublin", "EUR"), "Address.Country");
        assertField(locationJson("Bad Country Name", "Ireland", "Europe/Dublin", "EUR"), "Address.Country");
        assertField(locationJson("Bad Zone", "IE", "Not/AZone", "EUR"), "TimeZone");
        assertField(locationJson("Bad Currency", "IE", "Europe/Dublin", "EURO"), "Currency");
        // Money is stored in hundredths, so a currency without two decimals would be charged a wrong amount.
        assertField(locationJson("No Decimals", "JP", "Asia/Tokyo", "JPY"), "Currency");
        // ISO gives the ariary two decimals; Stripe charges it without any.
        assertField(locationJson("Ariary", "MG", "Indian/Antananarivo", "MGA"), "Currency");
        assertField(locationJson("Three Decimals", "KW", "Asia/Kuwait", "KWD"), "Currency");

        ResponseEntity<String> anonymous = restTemplate.postForEntity(
                LOCATIONS, jsonEntity(locationJson("Open", "IE", "Europe/Dublin", "EUR"), null), String.class);
        assertThat(anonymous.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        ResponseEntity<String> account = restTemplate.postForEntity(
                LOCATIONS,
                jsonEntity(locationJson("Open", "IE", "Europe/Dublin", "EUR"), accountToken("aoife")),
                String.class);
        assertThat(account.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    @Tag("#9110")
    void shouldPublishTheOrganisationAndKeepItsSlugAndPaymentMode() throws Exception {
        ResponseEntity<String> pub = restTemplate.getForEntity(ApiRoutes.ORGANISATION, String.class);
        assertThat(pub.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode publicBody = objectMapper.readTree(pub.getBody());
        assertThat(publicBody.at("/name").asString()).isEqualTo("Test Organisation");
        assertThat(publicBody.at("/currency").asString()).isEqualTo("EUR");
        assertThat(publicBody.at("/paymentMode").isMissingNode()).isTrue();

        JsonNode admin =
                objectMapper.readTree(get(ApiRoutes.ORGANISATION + "/admin").getBody());
        assertThat(admin.at("/slug").asString()).isEqualTo("bjjeire");
        assertThat(admin.at("/paymentMode").asString()).isEqualTo("CENTRAL");

        String update = """
                {"name":"Renamed Gym","logoUrl":"https://cdn.example/logo.png","faviconUrl":null,
                 "contactEmail":"desk@example.test","version":0}""";
        ResponseEntity<String> saved = restTemplate.exchange(
                ApiRoutes.ORGANISATION + "/admin", HttpMethod.PUT, jsonEntity(update), String.class);
        assertThat(saved.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode after = objectMapper.readTree(saved.getBody());
        assertThat(after.at("/name").asString()).isEqualTo("Renamed Gym");
        assertThat(after.at("/slug").asString()).isEqualTo("bjjeire");
        assertThat(after.at("/paymentMode").asString()).isEqualTo("CENTRAL");
        assertThat(after.at("/logoUrl").asString()).isEqualTo("https://cdn.example/logo.png");

        String httpLogo = update.replace("https://cdn.example/logo.png", "http://cdn.example/logo.png");
        ResponseEntity<String> rejected = restTemplate.exchange(
                ApiRoutes.ORGANISATION + "/admin", HttpMethod.PUT, jsonEntity(httpLogo), String.class);
        assertThat(rejected.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(rejected.getBody()).contains("LogoUrl");

        String stale = update.replace("\"version\":0", "\"version\":0");
        ResponseEntity<String> conflict = restTemplate.exchange(
                ApiRoutes.ORGANISATION + "/admin", HttpMethod.PUT, jsonEntity(stale), String.class);
        assertThat(conflict.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    @Tag("#9112")
    void shouldRefuseToCloseALocationThatIsStillInUseAndThenKeepItsHistory() throws Exception {
        String id = createdId(locationJson("Cork Gym", "IE", "Europe/Dublin", "EUR"));
        Competition coming =
                CompetitionTestData.competition("coming", CompetitionStatus.DRAFT, LocalDate.parse("2026-06-27"));
        coming.setLocationId(id);
        mongoTemplate.insert(coming);

        ResponseEntity<String> blocked = close(id, 0);
        assertThat(blocked.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(blocked.getBody()).contains("urn:bjjeire:location-in-use");

        mongoTemplate.remove(coming);
        Competition past =
                CompetitionTestData.competition("past", CompetitionStatus.DRAFT, LocalDate.parse("2026-05-01"));
        past.setLocationId(id);
        mongoTemplate.insert(past);
        MerchOrder paid = MerchOrder.builder()
                .status(OrderStatus.CONFIRMED)
                .locationId(id)
                .email("paid@example.test")
                .build();
        mongoTemplate.insert(paid);

        ResponseEntity<String> stillBlocked = close(id, 0);
        assertThat(stillBlocked.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(stillBlocked.getBody()).contains("urn:bjjeire:location-in-use");

        paid.setStatus(OrderStatus.DISPATCHED);
        mongoTemplate.save(paid);
        ResponseEntity<String> closed = close(id, 0);
        assertThat(closed.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode body = objectMapper.readTree(closed.getBody());
        assertThat(body.at("/state").asString()).isEqualTo("CLOSED");
        assertThat(body.at("/closedAt").isMissingNode()).isFalse();

        ResponseEntity<String> again = close(id, body.at("/version").asLong());
        assertThat(again.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(again.getBody()).contains("urn:bjjeire:conflict");
        assertThat(again.getBody()).doesNotContain("urn:bjjeire:location-in-use");

        JsonNode stillThere = objectMapper.readTree(get(LOCATIONS).getBody());
        assertThat(stillThere.at("/data").toString()).contains("Cork Gym");
        assertThat(mongoTemplate.findById(past.getId(), Competition.class)).isNotNull();

        ResponseEntity<String> newCompetition = restTemplate.postForEntity(
                ApiRoutes.COMPETITION,
                jsonEntity(
                        CompetitionTestData.commandJson("later", "2026-05-01T09:00:00Z", "2026-06-20T20:00:00Z", "[]")
                                .replace("bbbbbbbbbbbbbbbbbbbbbbbb", id)),
                String.class);
        assertThat(newCompetition.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(newCompetition.getBody()).contains("urn:bjjeire:location-closed");

        String product = """
                {"slug":"cork-tee","locationId":"%s","name":"Cork Tee","kind":"RASHGUARD",
                 "description":"A tee.","priceCents":4500,"sizes":[{"id":"M","stock":1}]}""".formatted(id);
        ResponseEntity<String> newProduct =
                restTemplate.postForEntity(ApiRoutes.PRODUCT + "/admin", jsonEntity(product), String.class);
        assertThat(newProduct.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(newProduct.getBody()).contains("urn:bjjeire:location-closed");
    }

    private void assertField(String body, String field) throws Exception {
        ResponseEntity<String> response = create(body);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(objectMapper.readTree(response.getBody()).toString()).contains(field);
    }

    private String createdId(String body) throws Exception {
        ResponseEntity<String> created = create(body);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return objectMapper.readTree(created.getBody()).at("/id").asString();
    }

    private ResponseEntity<String> create(String body) {
        return restTemplate.postForEntity(LOCATIONS, jsonEntity(body), String.class);
    }

    private ResponseEntity<String> get(String path) {
        return restTemplate.exchange(path, HttpMethod.GET, jsonEntity(null), String.class);
    }

    private ResponseEntity<String> close(String id, long version) {
        return restTemplate.postForEntity(
                LOCATIONS + "/" + id + "/close", jsonEntity("{\"version\":" + version + "}"), String.class);
    }

    private static String locationJson(String name, String country, String timeZone, String currency) {
        return """
                {"name":"%s","address":{"street":"1 Main Street","postcode":"D01","city":"Dublin","region":"Dublin","country":"%s"},
                 "timeZone":"%s","currency":"%s"}""".formatted(name, country, timeZone, currency);
    }
}
