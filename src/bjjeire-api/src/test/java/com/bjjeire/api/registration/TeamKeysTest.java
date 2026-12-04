package com.bjjeire.api.registration;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.account.Academy;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Grouping keys for academies and affiliations (research R8; spec 006 research R3). */
class TeamKeysTest {
    @Test
    @Tag("#9012")
    void shouldKeyEveryAcademyByItsNameIgnoringCaseSpacingAndAccents() {
        assertThat(TeamKeys.academyKey(new Academy("  Team   X ")))
                .isEqualTo(TeamKeys.academyKey(new Academy("team x")))
                .isEqualTo(TeamKeys.academyKey(new Academy("Téam X")))
                .isEqualTo("name:team x");
        assertThat(TeamKeys.affiliationKey("  ALLIANCE  bjj")).isEqualTo("alliance bjj");
        assertThat(TeamKeys.affiliationKey("Alliánce BJJ")).isEqualTo("alliance bjj");
    }

    @Test
    void shouldHaveNoKeyForNoAcademyOrNoAffiliation() {
        assertThat(TeamKeys.academyKey(null)).isNull();
        assertThat(TeamKeys.affiliationKey(null)).isNull();
        assertThat(TeamKeys.affiliationKey("   ")).isNull();
    }
}
