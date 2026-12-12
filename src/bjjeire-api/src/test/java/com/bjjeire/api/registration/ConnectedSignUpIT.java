package com.bjjeire.api.registration;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.PaymentRoute;
import com.bjjeire.api.competition.Belt;
import com.bjjeire.api.competition.Competition;
import com.bjjeire.api.competition.Division;
import com.bjjeire.api.competition.Gender;
import com.bjjeire.api.organisation.LocationState;
import com.bjjeire.api.organisation.OrganisationIds;
import com.bjjeire.api.organisation.OrganisationLocation;
import com.bjjeire.api.organisation.PaymentMode;
import com.bjjeire.api.testsupport.ConnectTestSupport;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * A sign-up is paid into the organisation's own account: the central one, or the hosting location's in per-location
 * mode. It is confirmed only by an event fetched back from Stripe, and refunded from the account that took it (spec 007
 * #9121, #9122, #9123, #9125).
 */
class ConnectedSignUpIT extends RegistrationIntegrationTest {
    private static final String AOIFE = accountToken("aoife");
    private static final String HERE = OrganisationIds.BOOTSTRAP_LOCATION;
    private static final String CENTRAL = "acct_central";

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @Tag("#9121")
    void shouldPayTheSignUpIntoTheCentralAccountAndConfirmItOnlyFromAnEventStripeServes() {
        ConnectTestSupport.connectCentral(mongoTemplate, CENTRAL);
        Division division = maleWhiteAdult("-76 kg");
        Competition competition = competitionAt(HERE, "central-paid", division);
        saveProfile(AOIFE, "Aoife", Gender.MALE, Belt.WHITE, ADULT_BIRTH_DATE);

        CompetitionRegistration registration = started(signUp(AOIFE, competition.getId(), division.getId()));

        assertThat(paymentGateway.checkouts()).hasSize(1);
        assertThat(paymentGateway.checkouts().getFirst().route())
                .isEqualTo(new PaymentRoute(CENTRAL, 0, "bjjeire", HERE));
        assertThat(registration.getPayment().getStripeAccount()).isEqualTo(CENTRAL);
        assertThat(registration.getPayment().getApplicationFeeCents()).isZero();

        // A body that claims the payment, signed, but which Stripe does not hold, confirms nothing (FR-013).
        String paid = checkoutEvent("evt_connect_paid", "checkout.session.completed", registration);
        String claimed = ConnectTestSupport.onAccount(CENTRAL, paid);
        ResponseEntity<String> forged = ConnectTestSupport.postConnectWebhook(
                restTemplate,
                claimed,
                ConnectTestSupport.signature(claimed, FIXED_NOW, ConnectTestSupport.CONNECT_WEBHOOK_SECRET));
        assertThat(forged.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(reload(registration).getStatus()).isEqualTo(RegistrationStatus.AWAITING_PAYMENT);

        ResponseEntity<String> delivered =
                ConnectTestSupport.deliver(restTemplate, connectGateway, CENTRAL, "evt_connect_paid", paid, FIXED_NOW);

        assertThat(delivered.getStatusCode()).as(delivered.getBody()).isEqualTo(HttpStatus.OK);
        assertThat(connectGateway.fetches()).contains(CENTRAL + "/evt_connect_paid");
        assertThat(reload(registration).getStatus()).isEqualTo(RegistrationStatus.CONFIRMED);
        JsonNode row = objectMapper
                .readTree(restTemplate
                        .exchange(
                                ApiRoutes.COMPETITION + "/" + competition.getId() + "/registration",
                                HttpMethod.GET,
                                jsonEntity(null, OWNER_TOKEN),
                                String.class)
                        .getBody())
                .at("/data/0");
        assertThat(row.at("/stripeAccount").asString()).isEqualTo(CENTRAL);
        assertThat(row.at("/applicationFeeCents").asInt()).isZero();
    }

    @Test
    @Tag("#9121")
    void shouldApplyARedeliveredConnectEventOnce() {
        ConnectTestSupport.connectCentral(mongoTemplate, CENTRAL);
        Division division = maleWhiteAdult("-76 kg");
        Competition competition = competitionAt(HERE, "central-twice", division);
        saveProfile(AOIFE, "Aoife", Gender.MALE, Belt.WHITE, ADULT_BIRTH_DATE);
        CompetitionRegistration registration = started(signUp(AOIFE, competition.getId(), division.getId()));
        String paid = checkoutEvent("evt_connect_twice", "checkout.session.completed", registration);

        ConnectTestSupport.deliver(restTemplate, connectGateway, CENTRAL, "evt_connect_twice", paid, FIXED_NOW);
        mailer.awaitSent(1);
        ResponseEntity<String> again =
                ConnectTestSupport.deliver(restTemplate, connectGateway, CENTRAL, "evt_connect_twice", paid, FIXED_NOW);

        assertThat(again.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(reload(registration).getStatus()).isEqualTo(RegistrationStatus.CONFIRMED);
        assertThat(mailer.sent()).hasSize(1);
        assertThat(mongoTemplate
                        .findById("evt_connect_twice", StripeEvent.class)
                        .isHandled())
                .isTrue();
    }

    @Test
    @Tag("#9121")
    void shouldPayTheHostingLocationsOwnAccountInPerLocationMode() {
        ConnectTestSupport.connectCentral(mongoTemplate, CENTRAL);
        String there = location("Cork Gym", "acct_cork");
        ConnectTestSupport.setMode(mongoTemplate, PaymentMode.PER_LOCATION);
        Division division = maleWhiteAdult("-76 kg");
        Competition competition = competitionAt(there, "cork-open", division);
        saveProfile(AOIFE, "Aoife", Gender.MALE, Belt.WHITE, ADULT_BIRTH_DATE);

        CompetitionRegistration registration = started(signUp(AOIFE, competition.getId(), division.getId()));

        assertThat(paymentGateway.checkouts().getFirst().route())
                .isEqualTo(new PaymentRoute("acct_cork", 0, "bjjeire", there));
        assertThat(registration.getPayment().getStripeAccount()).isEqualTo("acct_cork");
    }

    @Test
    @Tag("#9123")
    void shouldSellNothingAtALocationWithNoConnectedAccountInPerLocationMode() {
        ConnectTestSupport.connectCentral(mongoTemplate, CENTRAL);
        ConnectTestSupport.setMode(mongoTemplate, PaymentMode.PER_LOCATION);
        Division division = maleWhiteAdult("-76 kg");
        Competition competition = competitionAt(HERE, "unconnected", division);
        saveProfile(AOIFE, "Aoife", Gender.MALE, Belt.WHITE, ADULT_BIRTH_DATE);

        ResponseEntity<String> refused = signUp(AOIFE, competition.getId(), division.getId());

        assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        JsonNode problem = objectMapper.readTree(refused.getBody());
        assertThat(problem.at("/type").asString()).isEqualTo("urn:bjjeire:payment-account-missing");
        assertThat(problem.at("/detail").asString()).contains("cannot take payments");
        assertThat(paymentGateway.checkouts()).isEmpty();
        assertThat(mongoTemplate.findAll(CompetitionRegistration.class)).isEmpty();
        assertThat(placesTaken(competition.getId())).isZero();
    }

    @Test
    @Tag("#9122")
    void shouldRefundFromTheAccountThatTookThePayment() {
        ConnectTestSupport.connectCentral(mongoTemplate, CENTRAL);
        Division division = maleWhiteAdult("-76 kg");
        Competition competition = competitionAt(HERE, "refund-central", division);
        saveProfile(AOIFE, "Aoife", Gender.MALE, Belt.WHITE, ADULT_BIRTH_DATE);
        CompetitionRegistration registration = connectedConfirmed(competition, division, CENTRAL);

        ResponseEntity<String> cancelled = adminCancel(competition, registration);

        assertThat(cancelled.getStatusCode()).as(cancelled.getBody()).isEqualTo(HttpStatus.OK);
        assertThat(paymentGateway.refunds()).hasSize(1);
        assertThat(paymentGateway.refunds().getFirst().route())
                .isEqualTo(new PaymentRoute(CENTRAL, 0, "bjjeire", HERE));
    }

    @Test
    @Tag("#9122")
    void shouldRefundAPaymentTakenBeforeConnectionFromThePlatformAccount() {
        Division division = maleWhiteAdult("-76 kg");
        Competition competition = competitionAt(HERE, "refund-legacy", division);
        saveProfile(AOIFE, "Aoife", Gender.MALE, Belt.WHITE, ADULT_BIRTH_DATE);
        CompetitionRegistration registration = confirmedSignUp(AOIFE, competition, division);
        assertThat(registration.getPayment().getStripeAccount()).isNull();
        // The organisation connects its own account afterwards.
        ConnectTestSupport.connectCentral(mongoTemplate, CENTRAL);

        adminCancel(competition, registration);

        assertThat(paymentGateway.refunds().getFirst().route().stripeAccount()).isNull();
    }

    @Test
    @Tag("#9125")
    void shouldKeepTakenPaymentsWithTheirAccountAfterTheModeSwitches() {
        ConnectTestSupport.connectCentral(mongoTemplate, CENTRAL);
        ConnectTestSupport.connectLocation(mongoTemplate, HERE, "acct_here");
        Division division = maleWhiteAdult("-76 kg");
        Division other = maleWhiteAdult("-82 kg");
        Competition competition = competitionAt(HERE, "switch-mode", division, other);
        saveProfile(AOIFE, "Aoife", Gender.MALE, Belt.WHITE, ADULT_BIRTH_DATE);
        CompetitionRegistration before = connectedConfirmed(competition, division, CENTRAL);

        ConnectTestSupport.setMode(mongoTemplate, PaymentMode.PER_LOCATION);
        CompetitionRegistration after = started(signUp(AOIFE, competition.getId(), other.getId()));
        adminCancel(competition, before);

        assertThat(after.getPayment().getStripeAccount()).isEqualTo("acct_here");
        assertThat(paymentGateway.refunds().getFirst().route().stripeAccount()).isEqualTo(CENTRAL);
        assertThat(reload(before).getPayment().getStripeAccount()).isEqualTo(CENTRAL);
    }

    private CompetitionRegistration connectedConfirmed(Competition competition, Division division, String account) {
        CompetitionRegistration registration = started(signUp(AOIFE, competition.getId(), division.getId()));
        String eventId = "evt_paid_" + registration.getId();
        int mails = mailer.sent().size();
        ResponseEntity<String> paid = ConnectTestSupport.deliver(
                restTemplate,
                connectGateway,
                account,
                eventId,
                checkoutEvent(eventId, "checkout.session.completed", registration),
                FIXED_NOW);
        assertThat(paid.getStatusCode()).as(paid.getBody()).isEqualTo(HttpStatus.OK);
        mailer.awaitSent(mails + 1);
        CompetitionRegistration confirmed = reload(registration);
        assertThat(confirmed.getStatus()).isEqualTo(RegistrationStatus.CONFIRMED);
        return confirmed;
    }

    private ResponseEntity<String> adminCancel(Competition competition, CompetitionRegistration registration) {
        return restTemplate.exchange(
                ApiRoutes.COMPETITION + "/" + competition.getId() + "/registration/" + registration.getId() + "/cancel",
                HttpMethod.POST,
                jsonEntity("{ \"refund\": true }", OWNER_TOKEN),
                String.class);
    }

    private CompetitionRegistration started(ResponseEntity<String> response) {
        assertThat(response.getStatusCode()).as(response.getBody()).isEqualTo(HttpStatus.CREATED);
        Matcher id =
                Pattern.compile("\"registrationId\"\\s*:\\s*\"([0-9a-f]{24})\"").matcher(response.getBody());
        assertThat(id.find()).isTrue();
        return mongoTemplate.findById(id.group(1), CompetitionRegistration.class);
    }

    private Competition competitionAt(String locationId, String slug, Division... divisions) {
        Competition competition = publishedCompetition(slug, 10, divisions);
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(competition.getId())),
                new Update().set("locationId", locationId),
                Competition.class);
        apiCache.removeByTag(com.bjjeire.api.common.ApiCache.COMPETITIONS_TAG);
        return mongoTemplate.findById(competition.getId(), Competition.class);
    }

    private String location(String name, String account) {
        return mongoTemplate
                .insert(OrganisationLocation.builder()
                        .name(name)
                        .timeZone("Europe/Dublin")
                        .currency("EUR")
                        .state(LocationState.OPEN)
                        .stripeAccountId(account)
                        .version(0L)
                        .build())
                .getId();
    }
}
