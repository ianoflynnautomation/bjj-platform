package com.bjjeire.api.registration;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Merges differently typed academy or affiliation names in one competition, so points are not split (FR-007).
 *
 * @param fromKeys the grouping keys to rewrite, as {@code TeamKeys} builds them ({@code name:team x}, or an
 *     affiliation's normalised name)
 * @param target the name every matching sign-up shows from now on
 * @param targetGymId retired with the Irish directory (spec 006, #9014): not part of the contract, and refused with 400
 *     {@code ACADEMY_GYM_RETIRED} when a client still sends it
 */
public record MergeTeamsCommand(
        @NotNull TeamKind kind,
        @NotEmpty @Size(max = 50) List<@NotBlank @Size(max = 120) String> fromKeys,
        @NotBlank @Size(max = 80) String target,
        @Schema(hidden = true) String targetGymId) {}
