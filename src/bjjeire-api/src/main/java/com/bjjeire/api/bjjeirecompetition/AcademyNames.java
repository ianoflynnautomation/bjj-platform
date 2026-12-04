package com.bjjeire.api.bjjeirecompetition;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * How academy and affiliation names compare (spec 006, data-model.md § Academy): trimmed, runs of whitespace collapsed,
 * lower-cased and with accents stripped, so "Gym X", "gym x" and "Gým X" are one academy. Team points group by it and
 * academy suggestions merge spellings by it.
 */
public final class AcademyNames {
    private static final Pattern COMBINING_MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    private AcademyNames() {}

    /**
     * Returns the comparison form of a name.
     *
     * @param name a typed or stored name
     * @return the normalised name, or null for null or blank
     */
    public static String normalise(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        String stripped = COMBINING_MARKS
                .matcher(Normalizer.normalize(name.trim(), Normalizer.Form.NFD))
                .replaceAll("");
        return WHITESPACE.matcher(stripped).replaceAll(" ").toLowerCase(Locale.ROOT);
    }

    /**
     * Returns the key academy points group by.
     *
     * @param name the academy's display name
     * @return {@code name:<normalised>}, or null for no academy
     */
    public static String academyKey(String name) {
        String normalised = normalise(name);
        return normalised == null ? null : "name:" + normalised;
    }
}
