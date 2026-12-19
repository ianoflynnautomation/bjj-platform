package com.bjjeire.api.metrics;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/**
 * A period of local days, read where each location is (spec 010 slice S10). Locations are grouped by zone, and each
 * group reads the same dates at its own midnights.
 *
 * @param slices the locations of each zone, with the period's first and last day there
 */
public record MetricPeriod(List<Slice> slices) {
    public MetricPeriod {
        slices = slices.stream().filter(slice -> !slice.locationIds().isEmpty()).toList();
    }

    /** @return whether no location is in the period */
    public boolean isEmpty() {
        return slices.isEmpty();
    }

    /** @return every location in the period */
    public List<String> locationIds() {
        return slices.stream().flatMap(slice -> slice.locationIds().stream()).toList();
    }

    /** @return the same period at one of its locations, or empty when it is not in it */
    public MetricPeriod at(String locationId) {
        return new MetricPeriod(slices.stream()
                .filter(slice -> slice.locationIds().contains(locationId))
                .map(slice -> new Slice(slice.zone(), slice.from(), slice.to(), List.of(locationId)))
                .toList());
    }

    /**
     * @param zone the zone the days are read in
     * @param from the first day
     * @param to the last day, included
     * @param locationIds the locations in that zone
     */
    public record Slice(ZoneId zone, LocalDate from, LocalDate to, List<String> locationIds) {
        public Slice {
            locationIds = List.copyOf(locationIds);
        }
    }
}
