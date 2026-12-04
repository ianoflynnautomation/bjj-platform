package com.bjjeire.api.bjjeirecompetition;

/**
 * An academy name competitors have already used on a confirmed sign-up (spec 006, #9013). Names only, never who uses
 * them.
 *
 * @param name the most frequent spelling of the academy
 */
public record AcademySuggestionDto(String name) {}
