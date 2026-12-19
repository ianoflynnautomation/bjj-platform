package com.bjjeire.api.member;

/**
 * A member's own choice about member insights (spec 010 FR-086a). It carries nothing else: never a label.
 *
 * @param optOut true when they are left out of labels and drafted messages from the next nightly run
 */
public record InsightsOptOutDto(boolean optOut) {}
