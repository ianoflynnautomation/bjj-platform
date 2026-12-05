package com.bjjeire.api.registration;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.competition.CompetitionDto;
import com.bjjeire.api.competition.CompetitionStatus;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

/** A sign-up mail states the competition's currency, not a fixed euro amount (#9113). */
class RegistrationMailsTest {
    @Test
    void shouldConfirmADollarSignUpInDollars() {
        CompetitionDto competition = new CompetitionDto(
                "id",
                "open",
                "Open",
                "A competition.",
                LocalDate.parse("2026-06-27"),
                null,
                4500,
                "USD",
                "cccccccccccccccccccccccc",
                "America/New_York",
                null,
                null,
                null,
                0,
                CompetitionStatus.PUBLISHED,
                null,
                List.of(),
                0L);

        String body = RegistrationMails.confirmed("athlete@example.test", competition, null, 4500)
                .body();

        assertThat(body).contains("USD 45.00");
        assertThat(body).doesNotContain("€");
    }
}
