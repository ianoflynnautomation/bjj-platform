package com.bjjeire.api.web;

/**
 * Who a flag is evaluated for.
 *
 * <p>Catalogue flags are environment toggles, not per-person experiments. The public endpoint always evaluates
 * {@link #anonymous()}. A server-side caller may pass an opaque {@code subjectKey} (for example a token {@code sub})
 * for a future targeted provider. Email addresses and display names are rejected so this type cannot become a store for
 * direct identifiers. {@link #toString()} never includes the key.
 */
public record FeatureFlagContext(String subjectKey, String locationId) {
    private static final int MAX_SUBJECT_KEY_LENGTH = 128;

    /**
     * A context for a subject, with no location. Organisation flags then answer "on at any location".
     *
     * @param subjectKey opaque token subject, or null
     */
    public FeatureFlagContext(String subjectKey) {
        this(subjectKey, null);
    }

    public FeatureFlagContext {
        subjectKey = normalSubject(subjectKey);
        if (locationId != null) {
            String trimmed = locationId.trim();
            locationId = trimmed.isEmpty() ? null : trimmed;
        }
    }

    /**
     * Returns a context with no subject and no location.
     *
     * @return anonymous evaluation
     */
    public static FeatureFlagContext anonymous() {
        return new FeatureFlagContext(null, null);
    }

    /**
     * Returns a context that asks whether a flag is on at one location.
     *
     * @param locationId an organisation location id
     * @return evaluation at that location
     */
    public static FeatureFlagContext at(String locationId) {
        return new FeatureFlagContext(null, locationId);
    }

    @Override
    public String toString() {
        if (subjectKey == null && locationId == null) {
            return "FeatureFlagContext[anonymous]";
        }
        return subjectKey == null ? "FeatureFlagContext[location]" : "FeatureFlagContext[subject]";
    }

    private static String normalSubject(String subjectKey) {
        if (subjectKey == null) {
            return null;
        }
        String trimmed = subjectKey.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        rejectDirectIdentifier(trimmed);
        return trimmed;
    }

    private static void rejectDirectIdentifier(String candidate) {
        if (candidate.length() > MAX_SUBJECT_KEY_LENGTH || containsDirectIdentifier(candidate)) {
            throw new IllegalArgumentException("subjectKey must be an opaque identifier");
        }
    }

    private static boolean containsDirectIdentifier(String candidate) {
        return candidate.indexOf('@') >= 0 || candidate.chars().anyMatch(Character::isWhitespace);
    }
}
