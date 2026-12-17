package com.bjjeire.api.belt;

/**
 * One step in a belt system: the next stripe on a belt, or the next belt with no stripes.
 *
 * @param fromRank null for the system's first rank with no stripes
 * @param fromStripe null with {@code fromRank}
 */
public record RankStep(String fromRank, Integer fromStripe, String toRank, int toStripe) {}
