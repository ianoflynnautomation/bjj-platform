package com.bjjeire.api.registration;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.competition.Belt;
import com.bjjeire.api.competition.Competition;
import com.bjjeire.api.competition.Division;
import com.bjjeire.api.competition.Gender;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

/**
 * Two copies that share one lock provider run a due hold sweep once (#9150). The sweep releases the place and asks
 * Stripe once. It sends no mail, so {@link com.bjjeire.api.testsupport.RecordingMailer} stays empty.
 */
@Tag("#9150")
class HoldSweepLockIT extends RegistrationIntegrationTest {
    private static final String AOIFE = accountToken("aoife");

    @Autowired
    private HoldSweep holdSweep;

    @Test
    void shouldReleaseADueHoldOnceWhenTwoCopiesSweepTogether() throws Exception {
        Division division = maleWhiteAdult("-76 kg");
        Competition competition = publishedCompetition("sweep-lock", 5, division);
        saveProfile(AOIFE, "Aoife", Gender.MALE, Belt.WHITE, ADULT_BIRTH_DATE);
        String body = signUp(AOIFE, competition.getId(), division.getId()).getBody();
        String id = body.replaceAll("(?s).*\"registrationId\"\\s*:\\s*\"([0-9a-f]{24})\".*", "$1");
        CompetitionRegistration lapsed = mongoTemplate.findById(id, CompetitionRegistration.class);
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(lapsed.getId())),
                Update.update("holdExpiresAt", FIXED_NOW.minus(Duration.ofMinutes(5))),
                CompetitionRegistration.class);
        paymentGateway.setCheckoutStatus(
                lapsed.getPayment().getCheckoutSessionId(), PaymentGateway.CheckoutStatus.EXPIRED);
        paymentGateway.holdNextStatusLookup();

        CompletableFuture<Void> first = CompletableFuture.runAsync(holdSweep::sweep);
        Awaitility.await().atMost(Duration.ofSeconds(5)).until(() -> paymentGateway.statusLookups() >= 1);
        CompletableFuture<Void> second = CompletableFuture.runAsync(holdSweep::sweep);

        assertThat(second.get(2, TimeUnit.SECONDS)).isNull();
        assertThat(paymentGateway.statusLookups()).isEqualTo(1);
        assertThat(mailer.sent()).isEmpty();

        paymentGateway.releaseStatusLookups();
        assertThat(first.get(5, TimeUnit.SECONDS)).isNull();
        CompetitionRegistration expired = mongoTemplate.findById(lapsed.getId(), CompetitionRegistration.class);
        assertThat(expired.getStatus()).isEqualTo(RegistrationStatus.EXPIRED);
        assertThat(paymentGateway.statusLookups()).isEqualTo(1);
        assertThat(mailer.sent()).isEmpty();
    }
}
