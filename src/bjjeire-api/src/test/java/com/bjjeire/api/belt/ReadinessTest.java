package com.bjjeire.api.belt;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.belt.Readiness.Check;
import com.bjjeire.api.belt.Readiness.Inputs;
import com.bjjeire.api.belt.Readiness.Result;
import com.bjjeire.api.belt.Readiness.Step;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** The readiness rules: which step is next, and what a member met and still needs ({@code #9231}). */
@Tag("#9231")
class ReadinessTest {
    private static final LocalDate TODAY = LocalDate.parse("2026-05-31");
    private static final List<BeltRank> ADULT = List.of(
            new BeltRank("white", "White", "#FFFFFF", 4, 1),
            new BeltRank("blue", "Blue", "#1D4ED8", 4, 2),
            new BeltRank("black", "Black", "#000000", 0, 3));

    @Test
    void shouldStepToTheNextStripeThenTheNextBeltThenStopAtTheTop() {
        assertThat(Readiness.next(ADULT, null, 0)).contains(new Step("white", 0));
        assertThat(Readiness.next(ADULT, "white", 2)).contains(new Step("white", 3));
        assertThat(Readiness.next(ADULT, "white", 4)).contains(new Step("blue", 0));
        assertThat(Readiness.next(ADULT, "blue", 4)).contains(new Step("black", 0));
        assertThat(Readiness.next(ADULT, "black", 0)).isEmpty();
    }

    @Test
    void shouldBeReadyWhenEveryRequirementIsMetAndListWhatWasMet() {
        RankRequirement requirement = requirement(30, 12, 16, List.of("armbar"));
        Inputs inputs = new Inputs(
                30, TODAY.minusWeeks(12), LocalDate.parse("2000-01-01"), Set.of("armbar"), Map.of("armbar", "Armbar"));

        Result result = Readiness.evaluate(ADULT, "blue", 0, requirement, inputs, TODAY);

        assertThat(result.next()).isEqualTo(new Step("blue", 1));
        assertThat(result.requirementsSet()).isTrue();
        assertThat(result.ready()).isTrue();
        assertThat(result.missing()).isEmpty();
        assertThat(result.met())
                .containsExactly(
                        new Check(Readiness.CLASSES, 30, 30, null, null),
                        new Check(Readiness.WEEKS_AT_RANK, 12, 12, null, null),
                        new Check(Readiness.AGE, 16, 26, null, null),
                        new Check(Readiness.CURRICULUM, 1, 1, "armbar", "Armbar"));
    }

    @Test
    void shouldListWhatIsMissingAndNotBeReady() {
        RankRequirement requirement = requirement(30, 12, 16, List.of("armbar", "triangle"));
        Inputs inputs = new Inputs(
                29,
                TODAY.minusWeeks(11).minusDays(6),
                LocalDate.parse("2012-06-01"),
                Set.of("armbar"),
                Map.of("armbar", "Armbar", "triangle", "Triangle"));

        Result result = Readiness.evaluate(ADULT, "blue", 0, requirement, inputs, TODAY);

        assertThat(result.ready()).isFalse();
        assertThat(result.met()).containsExactly(new Check(Readiness.CURRICULUM, 1, 1, "armbar", "Armbar"));
        assertThat(result.missing())
                .containsExactly(
                        new Check(Readiness.CLASSES, 30, 29, null, null),
                        new Check(Readiness.WEEKS_AT_RANK, 12, 11, null, null),
                        new Check(Readiness.AGE, 16, 13, null, null),
                        new Check(Readiness.CURRICULUM, 1, 0, "triangle", "Triangle"));
    }

    @Test
    void shouldNotMeetAnAgeRequirementWithoutADateOfBirth() {
        Result result = Readiness.evaluate(
                ADULT,
                "blue",
                0,
                requirement(null, null, 16, List.of()),
                new Inputs(0, TODAY, null, Set.of(), Map.of()),
                TODAY);

        assertThat(result.ready()).isFalse();
        assertThat(result.missing()).containsExactly(new Check(Readiness.AGE, 16, 0, null, null));
    }

    @Test
    void shouldNeverBeReadyWhenTheNextStepHasNoRequirement() {
        Result result = Readiness.evaluate(
                ADULT, "blue", 0, null, new Inputs(500, TODAY.minusYears(3), null, Set.of(), Map.of()), TODAY);

        assertThat(result.next()).isEqualTo(new Step("blue", 1));
        assertThat(result.requirementsSet()).isFalse();
        assertThat(result.ready()).isFalse();
        assertThat(result.met()).isEmpty();
        assertThat(result.missing()).isEmpty();
    }

    @Test
    void shouldNotBeReadyAtTheTopOfTheSystem() {
        Result result = Readiness.evaluate(
                ADULT,
                "black",
                0,
                requirement(1, null, null, List.of()),
                new Inputs(500, TODAY.minusYears(3), null, Set.of(), Map.of()),
                TODAY);

        assertThat(result.next()).isNull();
        assertThat(result.ready()).isFalse();
    }

    private static RankRequirement requirement(
            Integer minClasses, Integer minWeeks, Integer minAge, List<String> curriculumItemIds) {
        return RankRequirement.builder()
                .beltSystemId("system")
                .step(new RankStep("blue", 0, "blue", 1))
                .minClasses(minClasses)
                .minWeeksAtRank(minWeeks)
                .minAge(minAge)
                .curriculumItemIds(curriculumItemIds)
                .build();
    }
}
