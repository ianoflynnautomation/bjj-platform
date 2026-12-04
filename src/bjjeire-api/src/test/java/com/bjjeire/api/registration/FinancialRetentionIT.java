package com.bjjeire.api.registration;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.competition.Belt;
import com.bjjeire.api.competition.Competition;
import com.bjjeire.api.competition.Division;
import com.bjjeire.api.competition.Gender;
import java.time.Duration;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** Account deletion anonymises sign-ups and keeps payment records for six years (FR-013, research R11). */
class FinancialRetentionIT extends RegistrationIntegrationTest {
    private static final String AOIFE = accountToken("aoife");
    private static final String CIARAN = accountToken("ciaran");

    @Autowired
    private FinancialRecordsSweep sweep;

    @Test
    @Tag("#5012")
    void shouldAnonymiseTheSignUpsAndKeepTheirPaymentRecordsForSixYears() {
        CompetitionRegistration cancelled = cancelledSignUp(AOIFE, "Aoife", "retention-delete");

        ResponseEntity<String> deleted = restTemplate.exchange(
                ApiRoutes.ACCOUNT + "/me", HttpMethod.DELETE, jsonEntity("", AOIFE), String.class);

        assertThat(deleted.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        CompetitionRegistration anonymised = reload(cancelled);
        assertThat(anonymised.getAccountId()).isNull();
        assertThat(anonymised.getDisplayName()).isEqualTo(CompetitionRegistration.DELETED_DISPLAY_NAME);
        assertThat(anonymised.getFinancialRecordsExpireAt())
                .isEqualTo(FIXED_NOW.atOffset(ZoneOffset.UTC).plusYears(6).toInstant());
        assertThat(anonymised.getPayment().getAmountCents()).isEqualTo(2500);
        assertThat(anonymised.getRefund().getAmountCents()).isEqualTo(2500);
        assertThat(anonymised.getDivisionId()).isEqualTo(cancelled.getDivisionId());
    }

    @Test
    @Tag("#5012")
    void shouldRemovePaymentAndRefundOnlyFromSignUpsPastTheirRetention() {
        CompetitionRegistration expired = cancelledSignUp(AOIFE, "Aoife", "retention-past");
        CompetitionRegistration kept = cancelledSignUp(CIARAN, "Ciaran", "retention-future");
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(expired.getId())),
                new Update()
                        .set("financialRecordsExpireAt", FIXED_NOW.minus(Duration.ofSeconds(1)))
                        .unset("accountId")
                        .set("displayName", CompetitionRegistration.DELETED_DISPLAY_NAME),
                CompetitionRegistration.class);
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(kept.getId())),
                Update.update("financialRecordsExpireAt", FIXED_NOW.plus(Duration.ofDays(1))),
                CompetitionRegistration.class);

        int removed = sweep.sweep();

        assertThat(removed).isEqualTo(1);
        CompetitionRegistration swept = reload(expired);
        assertThat(swept.getPayment()).isNull();
        assertThat(swept.getRefund()).isNull();
        assertThat(swept.getDisplayName()).isEqualTo(CompetitionRegistration.DELETED_DISPLAY_NAME);
        assertThat(swept.getDivisionId()).isEqualTo(expired.getDivisionId());
        assertThat(swept.getStatus()).isEqualTo(RegistrationStatus.CANCELLED);
        assertThat(reload(kept).getPayment()).isNotNull();
        assertThat(reload(kept).getRefund()).isNotNull();
        assertThat(sweep.sweep()).isZero();
    }

    private CompetitionRegistration cancelledSignUp(String token, String name, String slug) {
        Division division = maleWhiteAdult("-76 kg");
        Competition competition = publishedCompetition(slug, null, division);
        saveProfile(token, name, Gender.MALE, Belt.WHITE, ADULT_BIRTH_DATE);
        CompetitionRegistration confirmed = confirmedSignUp(token, competition, division);
        assertThat(cancel(token, confirmed.getId()).getStatusCode()).isEqualTo(HttpStatus.OK);
        return reload(confirmed);
    }
}
