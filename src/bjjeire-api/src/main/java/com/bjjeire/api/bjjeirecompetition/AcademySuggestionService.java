package com.bjjeire.api.bjjeirecompetition;

import java.util.List;

/** Academy names to suggest while a competitor or the organiser types one (spec 006, #9013). */
public interface AcademySuggestionService {
    /** The most suggestions one answer holds. */
    int LIMIT = 10;

    /**
     * Suggests academy names from confirmed sign-ups whose name contains the query, with case, spacing and accents
     * ignored.
     *
     * @param query the typed text, already checked to be 2–40 characters after trimming
     * @return at most {@link #LIMIT} names, by number of confirmed sign-ups (most first), then name
     */
    List<AcademySuggestionDto> suggest(String query);
}
