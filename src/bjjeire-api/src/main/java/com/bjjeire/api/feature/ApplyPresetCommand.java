package com.bjjeire.api.feature;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** Essentials or Complete, as a preview or as the change itself. */
public record ApplyPresetCommand(
        @NotBlank String preset, @NotNull Boolean dryRun, Boolean confirmImpact) {}
