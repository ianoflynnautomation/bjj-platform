package com.bjjeire.api.belt;

/**
 * One rank in a belt system.
 *
 * @param key stored on ranks and promotions; unique in the system
 * @param name what people see
 * @param colour {@code #RRGGBB}
 * @param stripes 0 to 4
 * @param order lower comes first; unique in the system
 */
public record BeltRank(String key, String name, String colour, int stripes, int order) {}
