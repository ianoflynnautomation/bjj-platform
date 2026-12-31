package com.bjjeire.api.forecast;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.billing.Invoice;
import com.bjjeire.api.billing.Payment;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.member.Member;
import com.bjjeire.api.membership.Membership;
import com.bjjeire.api.membership.MembershipPlan;
import com.bjjeire.api.membership.PlanPrice;
import com.bjjeire.api.organisation.LocationState;
import com.bjjeire.api.organisation.OrganisationIds;
import com.bjjeire.api.organisation.OrganisationLocation;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The revenue forecast (spec 010 slice S11). Today is 31 May 2026 in Dublin. Dublin has billed since June 2025 with no
 * cancellations, joiners or class packs, so every membership is certain to renew and each month's figure is its
 * scheduled charges, counted by hand below. Cork opened this month.
 */
class ForecastIT extends MongoIntegrationTest {
    private static final String HERE = OrganisationIds.BOOTSTRAP_LOCATION;
    private static final String THERE = "d5000000000000000000002f";
    private static final String FORECAST = ApiRoutes.FORECAST + "/admin";
    private static final String YEAR_END = ApiRoutes.ORGANISATION + "/admin/financial-year-end";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    /** Dublin's scheduled charges, May to December 2026, by hand. */
    private static final Map<String, Long> DUBLIN = new LinkedHashMap<>();

    static {
        // a and b: 5000 monthly, Jun-Dec. c: 5000 monthly on the 10th, ends 15 July. d: 1000 weekly on Mondays from
        // 1 June (5, 4, 5, 4, 4, 5, 4 Mondays). e is frozen.
        DUBLIN.put("2026-05", 0L);
        DUBLIN.put("2026-06", 20000L);
        DUBLIN.put("2026-07", 19000L);
        DUBLIN.put("2026-08", 15000L);
        DUBLIN.put("2026-09", 14000L);
        DUBLIN.put("2026-10", 14000L);
        DUBLIN.put("2026-11", 15000L);
        DUBLIN.put("2026-12", 14000L);
    }

    private final Map<String, String> memberships = new HashMap<>();
    private String monthly;
    private String weekly;

    @BeforeEach
    void dublinWithAYearOfBillingAndCorkOpenedThisMonth() {
        mongoTemplate.insert(OrganisationLocation.builder()
                .id(THERE)
                .name("Cork")
                .timeZone("Europe/Dublin")
                .currency("EUR")
                .state(LocationState.OPEN)
                .version(0L)
                .build());
        featureFlags.evict();
        for (String feature : List.of("Gym", "Billing", "RevenueForecasting")) {
            switchOn(feature);
        }
        monthly = plan("Monthly", MembershipPlan.MONTH, 5000, 4000);
        weekly = plan("Weekly", MembershipPlan.WEEK, 1000, 1000);

        membership("a", monthly, HERE, "2025-01-01", Membership.ACTIVE, "2026-06-05", null, null);
        membership("b", monthly, HERE, "2025-03-15", Membership.ACTIVE, "2026-06-20", null, null);
        membership("c", monthly, HERE, "2025-02-10", Membership.CANCELLING, "2026-06-10", "2026-07-15", "2026-05-10");
        membership("d", weekly, HERE, "2025-04-06", Membership.ACTIVE, "2026-06-01", null, null);
        membership("e", monthly, HERE, "2025-05-01", Membership.FROZEN, null, null, null);
        membership("f", monthly, THERE, "2026-05-20", Membership.ACTIVE, "2026-06-03", null, null);

        for (YearMonth month = YearMonth.of(2025, 6);
                !month.isAfter(YearMonth.of(2026, 5));
                month = month.plusMonths(1)) {
            payment(HERE, 15000, month.atDay(5));
        }
    }

    @Test
    @Tag("#9310")
    void shouldForecastEachMonthToTheFinancialYearEndWithARangeAndWhatItIsBasedOn() {
        JsonNode forecast = body(get(FORECAST, OWNER_TOKEN));

        assertThat(forecast.path("madeOn").asString()).isEqualTo("2026-05-31");
        assertThat(forecast.path("financialYearEnd").path("month").asInt()).isEqualTo(12);
        assertThat(forecast.path("financialYearEnd").path("day").asInt()).isEqualTo(31);
        assertThat(forecast.path("throughMonth").asString()).isEqualTo("2026-12");
        assertThat(forecast.path("uncertain").asBoolean()).isFalse();
        assertThat(forecast.path("historyMonths").asInt()).isEqualTo(11);
        JsonNode basis = forecast.path("basis");
        assertThat(basis.path("memberships").asInt()).isEqualTo(4);
        assertThat(basis.path("frozen").asInt()).isEqualTo(1);
        assertThat(basis.path("churnRate").asInt()).isZero();
        assertThat(basis.path("joinersPerMonth").asDouble()).isZero();
        assertThat(basis.path("windowMonths").asInt()).isEqualTo(11);

        JsonNode totals = series(forecast.path("totals"), "EUR");
        assertThat(expected(totals)).containsExactlyEntriesOf(DUBLIN);
        for (JsonNode month : totals.path("months")) {
            assertThat(month.path("low").asLong())
                    .as(month.toString())
                    .isEqualTo(month.path("expected").asLong());
            assertThat(month.path("high").asLong())
                    .as(month.toString())
                    .isEqualTo(month.path("expected").asLong());
            assertThat(month.path("nextYear").asBoolean()).isFalse();
        }
        assertThat(forecast.path("locationIds")).extracting(JsonNode::asString).containsExactly(HERE);

        // The forecast is kept, once a day for the same locations, with the day it was made.
        get(FORECAST, OWNER_TOKEN);
        List<Forecast> kept = mongoTemplate.findAll(Forecast.class);
        assertThat(kept).hasSize(1);
        assertThat(kept.getFirst().getMadeOn()).isEqualTo(LocalDate.parse("2026-05-31"));
        assertThat(kept.getFirst().getThroughMonth()).isEqualTo("2026-12");
    }

    @Test
    @Tag("#9310")
    void shouldShowALocationOpenedThisMonthSeparatelyWithNoHistory() {
        JsonNode forecast = body(get(FORECAST, OWNER_TOKEN));

        JsonNode cork = location(forecast, THERE);
        assertThat(cork.path("noHistory").asBoolean()).isTrue();
        assertThat(cork.path("name").asString()).isEqualTo("Cork");
        assertThat(cork.path("months").get(1).path("month").asString()).isEqualTo("2026-06");
        assertThat(cork.path("months").get(1).path("expected").asLong()).isEqualTo(4000);
        assertThat(location(forecast, HERE).path("noHistory").asBoolean()).isFalse();
        // Cork is not added into the totals.
        assertThat(expected(series(forecast.path("totals"), "EUR"))).containsExactlyEntriesOf(DUBLIN);
    }

    @Test
    @Tag("#9310")
    void shouldRunToTheOwnersFinancialYearEndAndShowTheNextYearMarkedInItsLastMonth() {
        ResponseEntity<String> refused = put(YEAR_END, "{\"month\":6,\"day\":30,\"version\":0}", MANAGER_TOKEN);
        assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        ResponseEntity<String> impossible = put(YEAR_END, "{\"month\":2,\"day\":30,\"version\":0}", OWNER_TOKEN);
        assertThat(impossible.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);

        JsonNode saved = body(put(YEAR_END, "{\"month\":6,\"day\":30,\"version\":0}", OWNER_TOKEN));
        assertThat(saved.path("financialYearEnd").path("month").asInt()).isEqualTo(6);
        assertThat(body(get(FORECAST, OWNER_TOKEN)).path("throughMonth").asString())
                .isEqualTo("2026-06");
        assertThat(put(YEAR_END, "{\"month\":5,\"day\":31,\"version\":0}", OWNER_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);

        body(put(
                YEAR_END,
                "{\"month\":5,\"day\":31,\"version\":" + saved.path("version").asLong() + "}",
                OWNER_TOKEN));
        JsonNode lastMonth = body(get(FORECAST, OWNER_TOKEN));
        assertThat(lastMonth.path("throughMonth").asString()).isEqualTo("2027-05");
        JsonNode months = series(lastMonth.path("totals"), "EUR").path("months");
        assertThat(months).hasSize(13);
        assertThat(months.get(0).path("month").asString()).isEqualTo("2026-05");
        assertThat(months.get(0).path("nextYear").asBoolean()).isFalse();
        for (int index = 1; index < 13; index++) {
            assertThat(months.get(index).path("nextYear").asBoolean())
                    .as(months.get(index).toString())
                    .isTrue();
        }
        assertThat(months.get(12).path("month").asString()).isEqualTo("2027-05");
    }

    @Test
    @Tag("#9311")
    void shouldFlagAShortHistoryAndForecastFromScheduledRenewalsOnly() {
        mongoTemplate.remove(new Query(), Payment.class);
        payment(HERE, 15000, LocalDate.parse("2026-04-05"));
        payment(HERE, 15000, LocalDate.parse("2026-05-05"));
        // A cancellation and joiners in April would weigh a longer history; renewals only ignores them.
        membership("g", monthly, HERE, "2025-06-01", Membership.CANCELLED, null, "2026-04-30", "2026-04-10");
        for (int joiner = 0; joiner < 5; joiner++) {
            mongoTemplate.insert(Member.builder()
                    .id(new ObjectId().toHexString())
                    .homeLocationId(HERE)
                    .state(Member.ACTIVE)
                    .createdAt(Instant.parse("2026-04-12T10:00:00Z"))
                    .build());
        }

        JsonNode forecast = body(get(FORECAST, OWNER_TOKEN));

        assertThat(forecast.path("historyMonths").asInt()).isEqualTo(1);
        assertThat(forecast.path("uncertain").asBoolean()).isTrue();
        assertThat(forecast.path("reasons")).extracting(JsonNode::asString).containsExactly("historyShort");
        JsonNode totals = series(forecast.path("totals"), "EUR");
        assertThat(expected(totals)).containsExactlyEntriesOf(DUBLIN);
        for (JsonNode month : totals.path("months")) {
            assertThat(month.path("low").asLong())
                    .isEqualTo(month.path("expected").asLong());
            assertThat(month.path("high").asLong())
                    .isEqualTo(month.path("expected").asLong());
        }
    }

    @Test
    @Tag("#9312")
    void shouldShowWhatIfsBesideTheBaseWithoutChangingBilling() {
        List<Membership> before = mongoTemplate.findAll(Membership.class);
        List<MembershipPlan> plansBefore = mongoTemplate.findAll(MembershipPlan.class);

        JsonNode tried = body(post(
                FORECAST,
                "{\"pricePercent\":10,\"joinersPercent\":0,\"cancellationsPercent\":0,"
                        + "\"newLocation\":{\"opensIn\":\"2026-09\",\"joinersPerMonth\":2,\"monthlyPrice\":4000,"
                        + "\"currency\":\"EUR\"}}",
                OWNER_TOKEN));

        assertThat(expected(series(tried.path("totals"), "EUR"))).containsExactlyEntriesOf(DUBLIN);
        JsonNode whatIf = tried.path("whatIf");
        assertThat(whatIf.path("changes").path("pricePercent").asInt()).isEqualTo(10);
        Map<String, Long> changed = expected(series(whatIf.path("totals"), "EUR"));
        // This month keeps today's prices; from June, 10 % more. From September, 2 joiners a month at 4000, and no
        // one cancels in this history.
        assertThat(changed.get("2026-05")).isZero();
        assertThat(changed.get("2026-06")).isEqualTo(22000);
        assertThat(changed.get("2026-08")).isEqualTo(16500);
        assertThat(changed.get("2026-09")).isEqualTo(15400 + 8000);
        assertThat(changed.get("2026-10")).isEqualTo(15400 + 16000);

        assertThat(mongoTemplate.findAll(Membership.class))
                .usingRecursiveFieldByFieldElementComparator()
                .containsExactlyInAnyOrderElementsOf(before);
        assertThat(mongoTemplate.findAll(MembershipPlan.class))
                .usingRecursiveFieldByFieldElementComparator()
                .containsExactlyInAnyOrderElementsOf(plansBefore);
        assertThat(mongoTemplate.count(new Query(), Invoice.class)).isZero();
        assertThat(mongoTemplate.count(new Query(), Forecast.class)).isZero();

        ResponseEntity<String> yen = post(
                FORECAST,
                "{\"newLocation\":{\"opensIn\":\"2026-09\",\"joinersPerMonth\":2,\"monthlyPrice\":4000,"
                        + "\"currency\":\"JPY\"}}",
                OWNER_TOKEN);
        assertThat(yen.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);

        ResponseEntity<String> tooMuch = post(FORECAST, "{\"pricePercent\":500}", OWNER_TOKEN);
        assertThat(tooMuch.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Tag("#9310")
    void shouldGiveTheForecastOnlyToOwnersAndManagersForTheirLocationsWhileItIsOn() {
        for (String token : List.of(COACH_TOKEN, FRONT_DESK_TOKEN)) {
            ResponseEntity<String> refused = get(FORECAST, token);
            assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(JSON.readTree(refused.getBody()).path("reason").asString())
                    .isEqualTo("role");
            assertThat(post(FORECAST, "{}", token).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        }
        JsonNode managers = body(get(FORECAST, MANAGER_TOKEN));
        assertThat(managers.path("locations")).hasSize(1);
        assertThat(managers.path("locations").get(0).path("locationId").asString())
                .isEqualTo(HERE);
        ResponseEntity<String> elsewhere = get(FORECAST + "?locationId=" + THERE, MANAGER_TOKEN);
        assertThat(elsewhere.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(JSON.readTree(elsewhere.getBody()).path("reason").asString()).isEqualTo("location");
        assertThat(get(FORECAST + "?locationId=" + new ObjectId().toHexString(), OWNER_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);

        switchOff("RevenueForecasting");
        assertThat(get(FORECAST, OWNER_TOKEN).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    // --- seed ---

    private String plan(String name, String period, int dublin, int cork) {
        String id = new ObjectId().toHexString();
        mongoTemplate.insert(MembershipPlan.builder()
                .id(id)
                .name(name)
                .kind(MembershipPlan.RECURRING)
                .period(period)
                .locationIds(new ArrayList<>(List.of(HERE, THERE)))
                .prices(new ArrayList<>(List.of(new PlanPrice(HERE, dublin, "EUR"), new PlanPrice(THERE, cork, "EUR"))))
                .build());
        return id;
    }

    private void membership(
            String key,
            String planId,
            String locationId,
            String startsOn,
            String state,
            String nextBillingOn,
            String endsOn,
            String cancelledOn) {
        String id = new ObjectId().toHexString();
        memberships.put(key, id);
        mongoTemplate.insert(Membership.builder()
                .id(id)
                .memberId(new ObjectId().toHexString())
                .planId(planId)
                .soldAtLocationId(locationId)
                .startsOn(LocalDate.parse(startsOn))
                .state(state)
                .nextBillingOn(nextBillingOn == null ? null : LocalDate.parse(nextBillingOn))
                .endsOn(endsOn == null ? null : LocalDate.parse(endsOn))
                .cancelledOn(cancelledOn == null ? null : LocalDate.parse(cancelledOn))
                .billingMode(Membership.PROCESSOR)
                .build());
    }

    private void payment(String locationId, int amount, LocalDate on) {
        mongoTemplate.insert(Payment.builder()
                .id(new ObjectId().toHexString())
                .locationId(locationId)
                .processor(Payment.STRIPE)
                .method(Payment.CARD)
                .amount(amount)
                .currency("EUR")
                .status(Payment.SUCCEEDED)
                .at(on.atTime(10, 0).atZone(java.time.ZoneOffset.UTC).toInstant())
                .build());
    }

    // --- switches ---

    private void switchOn(String feature) {
        putFeature(feature, "{\"scope\":\"allLocations\",\"version\":%d}");
    }

    private void switchOff(String feature) {
        putFeature(feature, "{\"scope\":\"off\",\"version\":%d,\"confirmImpact\":true}");
    }

    private void putFeature(String feature, String bodyTemplate) {
        long version = 0;
        for (JsonNode row : body(get(ApiRoutes.FEATURE_ADMIN, OWNER_TOKEN))) {
            if (feature.equals(row.path("feature").asString())
                    || feature.equals(row.path("follows").asString())) {
                version = row.path("version").asLong(0);
            }
        }
        ResponseEntity<String> saved = exchange(
                HttpMethod.PUT, ApiRoutes.FEATURE_ADMIN + "/" + feature, bodyTemplate.formatted(version), OWNER_TOKEN);
        assertThat(saved.getStatusCode()).as(feature + " " + saved.getBody()).isEqualTo(HttpStatus.OK);
        featureFlags.evict();
    }

    // --- reading ---

    private static JsonNode series(JsonNode totals, String currency) {
        for (JsonNode series : totals) {
            if (currency.equals(series.path("currency").asString())) {
                return series;
            }
        }
        throw new AssertionError("No " + currency + " series in " + totals);
    }

    private static JsonNode location(JsonNode forecast, String locationId) {
        for (JsonNode location : forecast.path("locations")) {
            if (locationId.equals(location.path("locationId").asString())) {
                return location;
            }
        }
        throw new AssertionError("No location " + locationId + " in " + forecast);
    }

    private static Map<String, Long> expected(JsonNode series) {
        Map<String, Long> months = new LinkedHashMap<>();
        for (JsonNode month : series.path("months")) {
            months.put(month.path("month").asString(), month.path("expected").asLong());
        }
        return months;
    }

    private static JsonNode body(ResponseEntity<String> response) {
        assertThat(response.getStatusCode()).as(response.getBody()).isEqualTo(HttpStatus.OK);
        return JSON.readTree(response.getBody());
    }

    private ResponseEntity<String> get(String path, String token) {
        return exchange(HttpMethod.GET, path, null, token);
    }

    private ResponseEntity<String> put(String path, String json, String token) {
        return exchange(HttpMethod.PUT, path, json, token);
    }

    private ResponseEntity<String> post(String path, String json, String token) {
        return exchange(HttpMethod.POST, path, json, token);
    }

    private ResponseEntity<String> exchange(HttpMethod method, String path, String json, String token) {
        return restTemplate.exchange(path, method, jsonEntity(json, token), String.class);
    }
}
