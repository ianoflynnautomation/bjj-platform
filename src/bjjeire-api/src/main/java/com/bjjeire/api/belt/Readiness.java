package com.bjjeire.api.belt;

import java.time.LocalDate;
import java.time.Period;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The readiness rules (FR-031, FR-032). Pure: the caller reads attendance, sign-offs and the requirement. A result is a
 * suggestion to a coach, never a promotion (umbrella FR-081).
 */
public final class Readiness {
    public static final String CLASSES = "minClasses";
    public static final String WEEKS_AT_RANK = "minWeeksAtRank";
    public static final String AGE = "minAge";
    public static final String CURRICULUM = "curriculum";

    private Readiness() {}

    /** A rank and its stripes. */
    public record Step(String rank, int stripes) {}

    /**
     * One requirement and how the member stands against it.
     *
     * @param requirement {@link #CLASSES}, {@link #WEEKS_AT_RANK}, {@link #AGE} or {@link #CURRICULUM}
     * @param required what the requirement asks; 1 for a curriculum item
     * @param actual what the member has; 1 or 0 for a curriculum item
     * @param curriculumItemId set for a curriculum item only
     * @param name the curriculum item's name, set for a curriculum item only
     */
    public record Check(String requirement, int required, int actual, String curriculumItemId, String name) {}

    /**
     * What the member has.
     *
     * @param classesSince classes at any location after {@code since}
     * @param since the date of the last promotion
     * @param dateOfBirth null when unknown
     * @param signedOff curriculum item ids a coach has signed off
     * @param itemNames curriculum item names by id
     */
    public record Inputs(
            int classesSince,
            LocalDate since,
            LocalDate dateOfBirth,
            Set<String> signedOff,
            Map<String, String> itemNames) {}

    /**
     * The next step, and whether the member is ready for it.
     *
     * @param next null at the top of the system
     * @param requirementsSet false when the next step has no requirement: then nobody is ready
     */
    public record Result(Step next, boolean requirementsSet, boolean ready, List<Check> met, List<Check> missing) {}

    /**
     * The step after {@code rank} and {@code stripes}: the next stripe on the same belt, else the next belt with no
     * stripes.
     *
     * @param rank null for a member with no rank yet: the first rank with no stripes is next
     * @return empty at the top of the system, or when the rank is no longer in it
     */
    public static Optional<Step> next(List<BeltRank> ranks, String rank, int stripes) {
        List<BeltRank> ordered = ordered(ranks);
        if (ordered.isEmpty()) {
            return Optional.empty();
        }
        if (rank == null) {
            return Optional.of(new Step(ordered.get(0).key(), 0));
        }
        for (int index = 0; index < ordered.size(); index++) {
            BeltRank current = ordered.get(index);
            if (!current.key().equals(rank)) {
                continue;
            }
            if (stripes < current.stripes()) {
                return Optional.of(new Step(rank, stripes + 1));
            }
            if (index + 1 < ordered.size()) {
                return Optional.of(new Step(ordered.get(index + 1).key(), 0));
            }
            return Optional.empty();
        }
        return Optional.empty();
    }

    /**
     * The step before {@code to}.
     *
     * @return empty for the first rank with no stripes
     */
    public static Optional<Step> previous(List<BeltRank> ranks, Step to) {
        if (to.stripes() > 0) {
            return Optional.of(new Step(to.rank(), to.stripes() - 1));
        }
        List<BeltRank> ordered = ordered(ranks);
        for (int index = 1; index < ordered.size(); index++) {
            if (ordered.get(index).key().equals(to.rank())) {
                BeltRank before = ordered.get(index - 1);
                return Optional.of(new Step(before.key(), before.stripes()));
            }
        }
        return Optional.empty();
    }

    /**
     * Where a step sits in the system, for comparing two steps. A rank no longer in the system sorts first.
     *
     * @return a number that grows with every stripe and belt
     */
    public static int position(List<BeltRank> ranks, String rank, int stripes) {
        int position = 0;
        for (BeltRank current : ordered(ranks)) {
            if (current.key().equals(rank)) {
                return position + stripes;
            }
            position += current.stripes() + 1;
        }
        return -1;
    }

    /**
     * Checks the member against the requirement for the step after their rank.
     *
     * @param requirement the requirement for that next step, or null when none is set
     * @param today the date the list is read, at the location
     */
    public static Result evaluate(
            List<BeltRank> ranks,
            String rank,
            int stripes,
            RankRequirement requirement,
            Inputs inputs,
            LocalDate today) {
        Step next = next(ranks, rank, stripes).orElse(null);
        if (next == null || requirement == null) {
            return new Result(next, next != null && requirement != null, false, List.of(), List.of());
        }
        List<Check> met = new ArrayList<>();
        List<Check> missing = new ArrayList<>();
        if (requirement.getMinClasses() != null) {
            sort(new Check(CLASSES, requirement.getMinClasses(), inputs.classesSince(), null, null), met, missing);
        }
        if (requirement.getMinWeeksAtRank() != null) {
            int weeks = inputs.since() == null ? 0 : (int) ChronoUnit.WEEKS.between(inputs.since(), today);
            sort(
                    new Check(WEEKS_AT_RANK, requirement.getMinWeeksAtRank(), Math.max(weeks, 0), null, null),
                    met,
                    missing);
        }
        if (requirement.getMinAge() != null) {
            checkAge(requirement.getMinAge(), inputs.dateOfBirth(), today, met, missing);
        }
        List<String> items =
                requirement.getCurriculumItemIds() == null ? List.of() : requirement.getCurriculumItemIds();
        for (String itemId : items) {
            int done = inputs.signedOff().contains(itemId) ? 1 : 0;
            sort(new Check(CURRICULUM, 1, done, itemId, inputs.itemNames().get(itemId)), met, missing);
        }
        return new Result(next, true, missing.isEmpty(), List.copyOf(met), List.copyOf(missing));
    }

    /** With no date of birth the age requirement is missing, never met. */
    private static void checkAge(
            int minAge, LocalDate dateOfBirth, LocalDate today, List<Check> met, List<Check> missing) {
        if (dateOfBirth == null) {
            missing.add(new Check(AGE, minAge, 0, null, null));
            return;
        }
        int age = Math.max(Period.between(dateOfBirth, today).getYears(), 0);
        sort(new Check(AGE, minAge, age, null, null), met, missing);
    }

    private static void sort(Check check, List<Check> met, List<Check> missing) {
        if (check.actual() >= check.required()) {
            met.add(check);
        } else {
            missing.add(check);
        }
    }

    private static List<BeltRank> ordered(List<BeltRank> ranks) {
        if (ranks == null) {
            return List.of();
        }
        return ranks.stream().sorted(Comparator.comparingInt(BeltRank::order)).toList();
    }
}
