package com.bjjeire.api.bjjeirecompetition;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** The academy-name normaliser shared by team keys and suggestions (spec 006, data-model.md § Academy). */
class AcademyNamesTest {
    @Test
    @Tag("#9013")
    void shouldIgnoreCaseSpacingAndAccents() {
        assertThat(AcademyNames.normalise("Gym X")).isEqualTo("gym x");
        assertThat(AcademyNames.normalise("  gym   x ")).isEqualTo("gym x");
        assertThat(AcademyNames.normalise("Gým X")).isEqualTo("gym x");
        assertThat(AcademyNames.normalise("Éire\tBJJ")).isEqualTo("eire bjj");
    }

    @Test
    @Tag("#9013")
    void shouldGiveNoKeyForNullOrBlank() {
        assertThat(AcademyNames.normalise(null)).isNull();
        assertThat(AcademyNames.normalise("   ")).isNull();
        assertThat(AcademyNames.academyKey(null)).isNull();
        assertThat(AcademyNames.academyKey(" ")).isNull();
    }

    @Test
    @Tag("#9012")
    void shouldKeyAnAcademyByItsNormalisedName() {
        assertThat(AcademyNames.academyKey("  Gým   X ")).isEqualTo("name:gym x");
    }
}
