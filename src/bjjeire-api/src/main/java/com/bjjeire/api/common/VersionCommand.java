package com.bjjeire.api.common;

import jakarta.validation.constraints.NotNull;

/** The version a caller last read, sent with a write that has no other fields. */
public record VersionCommand(@NotNull Long version) {}
