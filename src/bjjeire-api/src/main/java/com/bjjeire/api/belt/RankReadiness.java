package com.bjjeire.api.belt;

import com.bjjeire.api.belt.Readiness.Check;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** The last result of the readiness rules for one held rank. A cache: the readiness list recomputes it. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class RankReadiness {
    private boolean ready;
    private List<Check> met = new ArrayList<>();
    private List<Check> missing = new ArrayList<>();
    private Instant computedAt;
}
