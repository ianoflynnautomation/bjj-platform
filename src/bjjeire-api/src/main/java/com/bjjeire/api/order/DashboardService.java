package com.bjjeire.api.order;

import java.time.LocalDate;

/** The organiser's sales and stock dashboard (User Story 6). */
public interface DashboardService {

    /**
     * Sales and refunds in a period of Irish days, and the stock left now (#6022–#6024).
     *
     * @param from the first day; only for {@link DashboardPeriod#CUSTOM}
     * @param to the last day, included; only for {@link DashboardPeriod#CUSTOM}
     * @throws org.springframework.web.server.ResponseStatusException 400 for a custom period without both dates, or
     *     with {@code from} after {@code to}
     */
    DashboardDto dashboard(DashboardPeriod period, LocalDate from, LocalDate to);
}
