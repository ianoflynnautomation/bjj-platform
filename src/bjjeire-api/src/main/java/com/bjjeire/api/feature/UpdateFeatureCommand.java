package com.bjjeire.api.feature;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.List;

/** What an owner sends to change one feature switch. */
public record UpdateFeatureCommand(
        @NotBlank String scope,
        List<String> locationIds,
        Boolean agent,
        @NotNull Long version,
        Boolean confirmImpact) {}
