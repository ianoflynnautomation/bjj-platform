package com.bjjeire.api.timetable;

import jakarta.validation.constraints.NotNull;
import java.util.List;

/** A one-off change to a session. The class is left as it is. {@code startsAt} and {@code endsAt} are instants. */
public record UpdateSessionCommand(
        String startsAt,
        String endsAt,
        List<String> coachIds,
        @NotNull Long version) {}
