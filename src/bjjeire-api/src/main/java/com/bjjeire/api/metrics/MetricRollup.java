package com.bjjeire.api.metrics;

import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * One metric's value at one location on one day (ADR-0034). Written by recounting the metric's own rule, never by
 * adding to it, so a listener that runs twice and the nightly rebuild leave the same value.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(MetricRollup.ENTITY_NAME)
public class MetricRollup {
    public static final String ENTITY_NAME = "metricRollups";
    public static final String HOUR = "hour";
    public static final String WEEKDAY = "weekday";
    /** The {@code grain} of a compacted rollup; a daily one has none. */
    public static final String MONTH = "month";

    @Id
    private String id;

    private String locationId;

    /** Null for a daily rollup; {@link #MONTH} once compacted, when {@code day} is the month's first day. */
    private String grain;

    private LocalDate day;
    private String metric;

    /** Empty for a location's total. {@code checkInsByHour} has {@code hour} and {@code weekday}. */
    @Builder.Default
    private Map<String, String> dimensions = new LinkedHashMap<>();

    private long value;

    /** The {@link Metric#version()} that produced the value. */
    private int version;

    private Instant updatedAt;
}
