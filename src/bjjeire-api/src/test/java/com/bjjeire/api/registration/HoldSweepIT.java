package com.bjjeire.api.registration;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.competition.Belt;
import com.bjjeire.api.competition.Competition;
import com.bjjeire.api.competition.Division;
import com.bjjeire.api.competition.Gender;
import com.bjjeire.api.testsupport.ConnectTestSupport;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

/** The fallback that ends unpaid holds when Stripe's expiry event never arrives (FR-019, research R4). */
class HoldSweepIT extends RegistrationIntegrationTest {
    private static final String AOIFE = accountToken("aoife");
    private static final String CIARAN = accountToken("ciaran");
    private static final String NIAMH = accountToken("niamh");

    @Autowired
    private HoldSweep holdSweep;

    @Autowired
    private io.micrometer.core.instrument.MeterRegistry meterRegistry;

    @Test
    void shouldExpireALapsedHoldAndReleaseItsPlaceExactlyOnceWhenSweptTwice() {
        Division division = maleWhiteAdult("-76 kg");
        Competition competition = publishedCompetition("sweep", 5, division);
        CompetitionRegistration lapsed = signUpAs(AOIFE, "Aoife", competition, division);
        lapse(lapsed);

        holdSweep.sweep();
        holdSweep.sweep();

        CompetitionRegistration expired = mongoTemplate.findById(lapsed.getId(), CompetitionRegistration.class);
        assertThat(expired.getStatus()).isEqualTo(RegistrationStatus.EXPIRED);
        assertThat(expired.getActive()).isNull();
        assertThat(placesTaken(competition.getId())).isZero();
    }

    @Test
    void shouldReleaseThePlaceOnceWhenTwoInstancesSweepAtTheSameTime() {
        Division division = maleWhiteAdult("-76 kg");
        Competition competition = publishedCompetition("sweep-race", 5, division);
        lapse(signUpAs(AOIFE, "Aoife", competition, division));
        lapse(signUpAs(CIARAN, "Ciaran", competition, division));

        CompletableFuture.allOf(
                        CompletableFuture.runAsync(holdSweep::sweep),
                        CompletableFuture.runAsync(holdSweep::sweep),
                        CompletableFuture.runAsync(holdSweep::sweep))
                .join();

        assertThat(placesTaken(competition.getId())).isZero();
        assertThat(mongoTemplate.findAll(CompetitionRegistration.class))
                .allSatisfy(registration -> assertThat(registration.getStatus()).isEqualTo(RegistrationStatus.EXPIRED));
    }

    @Test
    void shouldLeaveConfirmedSignUpsAndUnexpiredHoldsAlone() {
        Division division = maleWhiteAdult("-76 kg");
        Competition competition = publishedCompetition("sweep-keep", 5, division);
        CompetitionRegistration confirmed = signUpAs(AOIFE, "Aoife", competition, division);
        postSignedWebhook(checkoutEvent("evt_keep", "checkout.session.completed", confirmed));
        CompetitionRegistration holding = signUpAs(CIARAN, "Ciaran", competition, division);
        CompetitionRegistration lapsed = signUpAs(NIAMH, "Niamh", competition, division);
        lapse(lapsed);

        holdSweep.sweep();

        assertThat(status(confirmed)).isEqualTo(RegistrationStatus.CONFIRMED);
        assertThat(status(holding)).isEqualTo(RegistrationStatus.AWAITING_PAYMENT);
        assertThat(status(lapsed)).isEqualTo(RegistrationStatus.EXPIRED);
        assertThat(placesTaken(competition.getId())).isEqualTo(2);
    }

    @Test
    @Tag("#9121")
    void shouldAskStripeAboutAConnectedCheckoutOnTheAccountThatHoldsIt() {
        // Asked on the platform account, Stripe would not know the session, and the sweep would release a paid place.
        ConnectTestSupport.connectCentral(mongoTemplate, "acct_central");
        Division division = maleWhiteAdult("-76 kg");
        Competition competition = publishedCompetition("sweep-connected", 5, division);
        CompetitionRegistration paid = signUpAs(AOIFE, "Aoife", competition, division);
        assertThat(paid.getPayment().getStripeAccount()).isEqualTo("acct_central");
        lapse(paid);
        paymentGateway.setCheckoutStatus(paid.getPayment().getCheckoutSessionId(), PaymentGateway.CheckoutStatus.PAID);

        holdSweep.sweep();

        assertThat(paymentGateway.statusAccounts()).containsOnly("acct_central");
        assertThat(status(paid)).isEqualTo(RegistrationStatus.AWAITING_PAYMENT);
    }

    @Test
    @Tag("#5015")
    void shouldNeverExpireAHoldWhoseCheckoutStripeReportsPaidAndRaiseOneAlert() {
        Division division = maleWhiteAdult("-76 kg");
        Competition competition = publishedCompetition("sweep-paid", 5, division);
        CompetitionRegistration paid = signUpAs(AOIFE, "Aoife", competition, division);
        lapse(paid);
        paymentGateway.setCheckoutStatus(paid.getPayment().getCheckoutSessionId(), PaymentGateway.CheckoutStatus.PAID);
        double alertsBefore = meterRegistry
                .counter(RegistrationServiceImpl.UNCONFIRMED_PAYMENT_METRIC)
                .count();

        holdSweep.sweep();
        holdSweep.sweep();

        CompetitionRegistration kept = mongoTemplate.findById(paid.getId(), CompetitionRegistration.class);
        assertThat(kept.getStatus()).isEqualTo(RegistrationStatus.AWAITING_PAYMENT);
        assertThat(kept.getPayment().getStatus()).isEqualTo(PaymentStatus.PENDING);
        assertThat(kept.getPayment().getUnconfirmedAlertedAt()).isEqualTo(FIXED_NOW);
        assertThat(placesTaken(competition.getId())).isEqualTo(1);
        assertThat(meterRegistry
                                .counter(RegistrationServiceImpl.UNCONFIRMED_PAYMENT_METRIC)
                                .count()
                        - alertsBefore)
                .isEqualTo(1.0);

        // The webhook still confirms it when it finally arrives.
        postSignedWebhook(checkoutEvent("evt_sweep_paid", "checkout.session.completed", kept));
        assertThat(status(paid)).isEqualTo(RegistrationStatus.CONFIRMED);
    }

    @Test
    void shouldWaitForTheCheckoutToCloseBeforeExpiringAHold() {
        Division division = maleWhiteAdult("-76 kg");
        Competition competition = publishedCompetition("sweep-margin", 5, division);
        CompetitionRegistration justLapsed = signUpAs(AOIFE, "Aoife", competition, division);
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(justLapsed.getId())),
                Update.update("holdExpiresAt", FIXED_NOW.minus(Duration.ofMinutes(1))),
                CompetitionRegistration.class);

        holdSweep.sweep();

        assertThat(status(justLapsed)).isEqualTo(RegistrationStatus.AWAITING_PAYMENT);
        assertThat(paymentGateway.statusLookups()).isZero();
    }

    @Test
    void shouldLeaveAHoldForTheNextSweepWhenStripeCannotBeAsked() {
        Division division = maleWhiteAdult("-76 kg");
        Competition competition = publishedCompetition("sweep-unknown", 5, division);
        CompetitionRegistration lapsed = signUpAs(AOIFE, "Aoife", competition, division);
        lapse(lapsed);
        paymentGateway.failStatusLookups(true);

        holdSweep.sweep();

        assertThat(status(lapsed)).isEqualTo(RegistrationStatus.AWAITING_PAYMENT);
        assertThat(placesTaken(competition.getId())).isEqualTo(1);
    }

    @Test
    @Tag("#5016")
    void shouldReleaseAHoldWhoseSessionStripeNoLongerKnowsSoTheCompetitorCanSignUpAgain() {
        Division division = maleWhiteAdult("-76 kg");
        Competition competition = publishedCompetition("sweep-gone", 5, division);
        CompetitionRegistration orphan = signUpAs(AOIFE, "Aoife", competition, division);
        lapse(orphan);
        // What StripePaymentGateway answers for resource_missing.
        paymentGateway.setCheckoutStatus(
                orphan.getPayment().getCheckoutSessionId(), PaymentGateway.CheckoutStatus.EXPIRED);

        holdSweep.sweep();

        assertThat(status(orphan)).isEqualTo(RegistrationStatus.EXPIRED);
        assertThat(placesTaken(competition.getId())).isZero();
        assertThat(signUp(AOIFE, competition.getId(), division.getId()).getStatusCode())
                .isEqualTo(org.springframework.http.HttpStatus.CREATED);
    }

    @Test
    void shouldAlertOnceAndStopAskingWhenStripeCannotReportAHoldForADay() {
        Division division = maleWhiteAdult("-76 kg");
        Competition competition = publishedCompetition("sweep-unknown-day", 5, division);
        CompetitionRegistration stuck = signUpAs(AOIFE, "Aoife", competition, division);
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(stuck.getId())),
                Update.update("holdExpiresAt", FIXED_NOW.minus(Duration.ofHours(25))),
                CompetitionRegistration.class);
        paymentGateway.failStatusLookups(true);
        double alertsBefore = meterRegistry
                .counter(RegistrationServiceImpl.UNCONFIRMED_PAYMENT_METRIC)
                .count();

        holdSweep.sweep();
        int lookupsAfterFirst = paymentGateway.statusLookups();
        holdSweep.sweep();

        CompetitionRegistration kept = mongoTemplate.findById(stuck.getId(), CompetitionRegistration.class);
        // It may have been paid: never expired blind. The organiser resolves it.
        assertThat(kept.getStatus()).isEqualTo(RegistrationStatus.AWAITING_PAYMENT);
        assertThat(kept.getPayment().getUnconfirmedAlertedAt()).isEqualTo(FIXED_NOW);
        assertThat(meterRegistry
                                .counter(RegistrationServiceImpl.UNCONFIRMED_PAYMENT_METRIC)
                                .count()
                        - alertsBefore)
                .isEqualTo(1.0);
        // Out of later batches, so it cannot crowd out other lapsed holds.
        assertThat(paymentGateway.statusLookups()).isEqualTo(lookupsAfterFirst);
    }

    private CompetitionRegistration signUpAs(String token, String name, Competition competition, Division division) {
        saveProfile(token, name, Gender.MALE, Belt.WHITE, ADULT_BIRTH_DATE);
        String body = signUp(token, competition.getId(), division.getId()).getBody();
        String id = body.replaceAll("(?s).*\"registrationId\"\\s*:\\s*\"([0-9a-f]{24})\".*", "$1");
        return mongoTemplate.findById(id, CompetitionRegistration.class);
    }

    private void lapse(CompetitionRegistration registration) {
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(registration.getId())),
                // Past the hold and the 2-minute Checkout margin: Stripe has closed the session too.
                Update.update("holdExpiresAt", FIXED_NOW.minus(Duration.ofMinutes(5))),
                CompetitionRegistration.class);
    }

    private RegistrationStatus status(CompetitionRegistration registration) {
        return mongoTemplate
                .findById(registration.getId(), CompetitionRegistration.class)
                .getStatus();
    }
}
