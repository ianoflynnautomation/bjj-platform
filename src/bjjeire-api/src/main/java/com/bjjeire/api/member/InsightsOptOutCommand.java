package com.bjjeire.api.member;

import jakarta.validation.constraints.NotNull;

/**
 * Sets a member's own choice about member insights (spec 010 FR-086a).
 *
 * @param optOut true to be left out of labels and drafted messages, false to be included again
 */
public record InsightsOptOutCommand(@NotNull Boolean optOut) {}
