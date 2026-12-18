package com.bjjeire.api.metrics;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Reads figures from the metric catalogue. Every caller that shows a figure, and the list behind it, comes through
 * here, so both read one rule (ADR-0034).
 */
public interface Metrics {
    /**
     * @param metric the catalogue entry
     * @param locationIds the caller's locations
     * @return the locations where the metric's feature is on, each read for today where it is
     */
    MetricWindow today(Metric metric, Collection<String> locationIds);

    /** @return how many records the metric matches */
    long count(Metric metric, MetricWindow window);

    /** @return the records behind the figure, of the metric's {@link MetricDefinitions#source source} type */
    List<?> records(Metric metric, MetricWindow window);

    /** @return the sum of the matched payments' amounts, by currency; for {@link Metric#REVENUE} */
    Map<String, Long> amountByCurrency(Metric metric, MetricWindow window);

    /**
     * @param metric a daily metric
     * @param locationIds the locations
     * @param from the first day
     * @param to the last day
     * @return each day's total over the locations, from the stored rollups; a day with none is 0
     */
    Map<LocalDate, Long> dailyTotals(Metric metric, Collection<String> locationIds, LocalDate from, LocalDate to);

    /**
     * Recounts the metric at one location on one day and stores it.
     *
     * @param metric a daily metric
     * @param locationId the location
     * @param day its local day
     */
    void refresh(Metric metric, String locationId, LocalDate day);
}
