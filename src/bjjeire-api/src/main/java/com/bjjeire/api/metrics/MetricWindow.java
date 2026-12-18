package com.bjjeire.api.metrics;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/**
 * Where and when a metric is read: one slice per time zone, each with its own local day. "Today" differs by zone, so
 * locations are grouped by zone and each group is read for its own day.
 *
 * @param slices the locations of each zone and the day there
 */
public record MetricWindow(List<Slice> slices) {
    public MetricWindow {
        slices = slices.stream().filter(slice -> !slice.locationIds().isEmpty()).toList();
    }

    /** @param slices one per zone */
    public static MetricWindow of(List<Slice> slices) {
        return new MetricWindow(slices);
    }

    /** @return whether no location is in the window */
    public boolean isEmpty() {
        return slices.isEmpty();
    }

    /** @return every location in the window */
    public List<String> locationIds() {
        return slices.stream().flatMap(slice -> slice.locationIds().stream()).toList();
    }

    /** @return the same locations, each on the last day of the month before its own day */
    public MetricWindow previousMonth() {
        return new MetricWindow(slices.stream()
                .map(slice ->
                        new Slice(slice.zone(), slice.day().withDayOfMonth(1).minusDays(1), slice.locationIds()))
                .toList());
    }

    /**
     * @param zone the zone the day is read in
     * @param day the local day
     * @param locationIds the locations in that zone
     */
    public record Slice(ZoneId zone, LocalDate day, List<String> locationIds) {
        public Slice {
            locationIds = List.copyOf(locationIds);
        }
    }
}
