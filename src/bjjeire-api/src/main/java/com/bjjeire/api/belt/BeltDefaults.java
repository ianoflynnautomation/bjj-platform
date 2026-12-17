package com.bjjeire.api.belt;

import java.util.ArrayList;
import java.util.List;

/** The adult and children's systems every organisation starts with (research R9). Black belt degrees are not here. */
final class BeltDefaults {
    private static final String WHITE = "#FFFFFF";
    private static final String GREY = "#9CA3AF";
    private static final String YELLOW = "#FACC15";
    private static final String ORANGE = "#F97316";
    private static final String GREEN = "#16A34A";

    private BeltDefaults() {}

    /** White, blue, purple, brown, black. Four stripes on each belt but black. */
    static List<BeltRank> adult() {
        return List.of(
                new BeltRank("white", "White", WHITE, 4, 1),
                new BeltRank("blue", "Blue", "#1D4ED8", 4, 2),
                new BeltRank("purple", "Purple", "#7E22CE", 4, 3),
                new BeltRank("brown", "Brown", "#78350F", 4, 4),
                new BeltRank("black", "Black", "#000000", 0, 5));
    }

    /** White, then grey, yellow, orange and green, each with a white bar, plain and a black bar. Four stripes each. */
    static List<BeltRank> kids() {
        List<BeltRank> ranks = new ArrayList<>();
        ranks.add(new BeltRank("white", "White", WHITE, 4, 1));
        int order = 2;
        for (String[] colour : new String[][] {
            {"grey", "Grey", GREY},
            {"yellow", "Yellow", YELLOW},
            {"orange", "Orange", ORANGE},
            {"green", "Green", GREEN}
        }) {
            ranks.add(new BeltRank(colour[0] + "-white", colour[1] + " and white", colour[2], 4, order++));
            ranks.add(new BeltRank(colour[0], colour[1], colour[2], 4, order++));
            ranks.add(new BeltRank(colour[0] + "-black", colour[1] + " and black", colour[2], 4, order++));
        }
        return List.copyOf(ranks);
    }
}
