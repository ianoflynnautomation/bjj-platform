package com.bjjeire.api.forecast;

import com.bjjeire.api.billing.Payment;
import com.bjjeire.api.common.StaffAccess;
import com.bjjeire.api.forecast.ForecastDtos.ForecastBasisDto;
import com.bjjeire.api.forecast.ForecastDtos.ForecastDto;
import com.bjjeire.api.forecast.ForecastDtos.ForecastLocationDto;
import com.bjjeire.api.forecast.ForecastDtos.ForecastMonthDto;
import com.bjjeire.api.forecast.ForecastDtos.ForecastSeriesDto;
import com.bjjeire.api.forecast.ForecastDtos.ForecastWhatIfDto;
import com.bjjeire.api.forecast.ForecastMaths.Cohort;
import com.bjjeire.api.forecast.ForecastMaths.History;
import com.bjjeire.api.forecast.ForecastMaths.Inputs;
import com.bjjeire.api.forecast.ForecastMaths.NewLocation;
import com.bjjeire.api.forecast.ForecastMaths.Observation;
import com.bjjeire.api.forecast.ForecastMaths.Projection;
import com.bjjeire.api.forecast.ForecastMaths.Rates;
import com.bjjeire.api.forecast.ForecastMaths.WhatIf;
import com.bjjeire.api.member.Member;
import com.bjjeire.api.membership.Membership;
import com.bjjeire.api.membership.MembershipPlan;
import com.bjjeire.api.membership.PlanPrice;
import com.bjjeire.api.metrics.Metric;
import com.bjjeire.api.metrics.MetricPeriod;
import com.bjjeire.api.metrics.Metrics;
import com.bjjeire.api.metrics.RevenuePart;
import com.bjjeire.api.organisation.FinancialYearEnd;
import com.bjjeire.api.organisation.LocationGuard;
import com.bjjeire.api.organisation.OrganisationIds;
import com.bjjeire.api.organisation.OrganisationLocation;
import com.bjjeire.api.organisation.OrganisationSettings;
import com.bjjeire.api.web.ApiProblems;
import com.bjjeire.api.web.FeatureFlagService;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndReplaceOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

/**
 * Builds the forecast's inputs from the organisation's own records and runs {@link ForecastMaths} (ADR-0034). Joins,
 * cancellations, memberships at a month's start and revenue are read through the metric catalogue, so they are the
 * figures the reports show. Schedules are each membership's own next billing day and plan period, as the billing run
 * reads them (ADR-0033).
 */
@Service
@Profile("!seeder")
public class ForecastServiceImpl implements ForecastService {
    static final String HISTORY_SHORT = "historyShort";
    private static final ZoneId FALLBACK_ZONE = ZoneId.of("Europe/Dublin");
    private static final Set<String> RUNNING =
            Set.of(Membership.TRIAL, Membership.ACTIVE, Membership.CANCELLING, Membership.PAST_DUE);
    private static final Set<String> PACK_KINDS = Set.of(MembershipPlan.CLASS_PACK, MembershipPlan.DROP_IN);

    private final MongoTemplate mongoTemplate;
    private final Metrics metrics;
    private final FeatureFlagService featureFlags;
    private final LocationGuard locationGuard;
    private final Clock clock;

    /** Wires the collaborators. */
    public ForecastServiceImpl(
            MongoTemplate mongoTemplate,
            Metrics metrics,
            FeatureFlagService featureFlags,
            LocationGuard locationGuard,
            Clock clock) {
        this.mongoTemplate = mongoTemplate;
        this.metrics = metrics;
        this.featureFlags = featureFlags;
        this.locationGuard = locationGuard;
        this.clock = clock;
    }

    @Override
    public ForecastDto forecast(List<String> locationIds) {
        ForecastDto forecast = make(scope(locationIds), WhatIf.NONE, null);
        keep(forecast);
        return forecast;
    }

    @Override
    public ForecastDto whatIf(ForecastWhatIfCommand command) {
        ForecastWhatIfCommand.NewLocationWhatIf opening = command.newLocation();
        WhatIf whatIf = new WhatIf(
                orZero(command.pricePercent()),
                orZero(command.joinersPercent()),
                orZero(command.cancellationsPercent()),
                opening == null
                        ? null
                        : new NewLocation(
                                YearMonth.parse(opening.opensIn()), opening.joinersPerMonth(), opening.monthlyPrice()));
        return make(scope(command.locationIds()), whatIf, command);
    }

    private static int orZero(Integer value) {
        return value == null ? 0 : value;
    }

    /**
     * When the forecast is made and the months it covers.
     *
     * @param today the first location's day
     * @param yearEnd the organisation's financial year end
     * @param end the year end on or after today
     * @param lastMonth whether today is in the year end's month, so the next year is shown too
     * @param through the last month forecast
     * @param months this month to {@code through}
     * @param share the part of this month still to come
     */
    private record Frame(
            LocalDate today,
            FinancialYearEnd yearEnd,
            LocalDate end,
            boolean lastMonth,
            YearMonth through,
            List<YearMonth> months,
            double share) {
        static Frame of(LocalDate today, FinancialYearEnd yearEnd) {
            LocalDate end = yearEnd.onOrAfter(today);
            YearMonth current = YearMonth.from(today);
            boolean lastMonth = current.equals(YearMonth.from(end));
            YearMonth through = lastMonth ? YearMonth.from(end.plusYears(1)) : YearMonth.from(end);
            List<YearMonth> months = new ArrayList<>();
            for (YearMonth month = current; !month.isAfter(through); month = month.plusMonths(1)) {
                months.add(month);
            }
            double share = (double) (today.lengthOfMonth() - today.getDayOfMonth() + 1) / today.lengthOfMonth();
            return new Frame(today, yearEnd, end, lastMonth, through, months, share);
        }

        List<ForecastMonthDto> rows(Projection projection) {
            return monthRows(projection, months, end, lastMonth);
        }
    }

    /**
     * What every series of one forecast shares.
     *
     * @param frame the months
     * @param past the history months
     * @param rates the cancellation rates
     * @param renewalsOnly a short history
     * @param plans every plan by id
     * @param runningAt the running memberships at each location
     */
    private record Basis(
            Frame frame,
            Past past,
            Rates rates,
            boolean renewalsOnly,
            Map<String, MembershipPlan> plans,
            Map<String, List<Membership>> runningAt) {
        Schedules schedules(List<String> locationIds) {
            return ForecastServiceImpl.schedules(locationIds, runningAt, plans, frame.today(), frame.months());
        }

        Inputs inputs(Schedules schedules, History history) {
            return new Inputs(
                    frame.months(),
                    frame.share(),
                    schedules.cohorts(),
                    rates,
                    history,
                    schedules.joinerValue(),
                    renewalsOnly);
        }
    }

    /**
     * @param totals one per currency
     * @param changed the same under the changes tried; empty on a plain read
     * @param memberships memberships renewing, over every series
     */
    private record Totals(List<ForecastSeriesDto> totals, List<ForecastSeriesDto> changed, int memberships) {}

    private ForecastDto make(List<String> scope, WhatIf whatIf, ForecastWhatIfCommand command) {
        Map<String, ZoneId> zones = locationGuard.zones();
        ZoneId zone = scope.isEmpty() ? FALLBACK_ZONE : zones.getOrDefault(scope.getFirst(), FALLBACK_ZONE);
        LocalDate today = LocalDate.now(clock.withZone(zone));
        List<String> billing = metrics.period(Metric.REVENUE, scope, today, today).locationIds().stream()
                .sorted()
                .toList();
        if (billing.isEmpty()) {
            throw ApiProblems.notFound();
        }
        Map<String, OrganisationLocation> locations = locations(billing);
        Frame frame = Frame.of(today, yearEnd());
        YearMonth current = YearMonth.from(today);
        LocalDate monthStart = current.atDay(1);
        List<String> withHistory =
                billing.stream().filter(id -> hasHistory(id, monthStart, zones)).toList();
        int historyMonths = historyMonths(withHistory, current, zone);
        boolean renewalsOnly = historyMonths < ForecastMaths.SHORT_HISTORY;
        int window = Math.min(ForecastMaths.WINDOW, historyMonths);
        Past past = past(withHistory, current, Math.min(ForecastMaths.SEASONAL_HISTORY, historyMonths), window);
        Basis basis = new Basis(
                frame,
                past,
                renewalsOnly ? Rates.none() : Rates.estimate(past.observations()),
                renewalsOnly,
                plans(),
                running(billing).stream().collect(Collectors.groupingBy(Membership::getSoldAtLocationId)));

        Totals totals = totals(basis, byCurrency(withHistory, locations), whatIf, command);
        List<ForecastLocationDto> perLocation = billing.stream()
                .map(id -> location(basis, id, locations.get(id), withHistory.contains(id)))
                .toList();
        return new ForecastDto(
                today,
                frame.yearEnd(),
                frame.through().toString(),
                historyMonths,
                renewalsOnly,
                renewalsOnly ? List.of(HISTORY_SHORT) : List.of(),
                withHistory,
                basisDto(basis, withHistory, totals.memberships(), window),
                totals.totals(),
                perLocation,
                command == null ? null : new ForecastWhatIfDto(command, totals.changed()));
    }

    private static Map<String, List<String>> byCurrency(
            List<String> withHistory, Map<String, OrganisationLocation> locations) {
        Map<String, List<String>> byCurrency = new TreeMap<>();
        for (String locationId : withHistory) {
            byCurrency
                    .computeIfAbsent(currency(locations.get(locationId)), currency -> new ArrayList<>())
                    .add(locationId);
        }
        return byCurrency;
    }

    /** One series per currency over the locations with history, and under the changes tried, the same beside. */
    private static Totals totals(
            Basis basis, Map<String, List<String>> byCurrency, WhatIf whatIf, ForecastWhatIfCommand command) {
        String openingCurrency =
                whatIf.newLocation() == null ? null : command.newLocation().currency();
        List<ForecastSeriesDto> totals = new ArrayList<>();
        List<ForecastSeriesDto> changed = new ArrayList<>();
        int memberships = 0;
        for (Map.Entry<String, List<String>> group : byCurrency.entrySet()) {
            Schedules schedules = basis.schedules(group.getValue());
            memberships += schedules.count();
            History history = basis.past().history(group.getValue());
            Inputs inputs = basis.inputs(schedules, history);
            long packs = basis.renewalsOnly() ? 0 : Math.round(recentMean(history.packs()));
            totals.add(series(group.getKey(), inputs, packs, WhatIf.NONE, basis.frame()));
            if (command != null) {
                // A new location opens in its own currency's series only.
                WhatIf here = group.getKey().equals(openingCurrency)
                        ? whatIf
                        : new WhatIf(
                                whatIf.pricePercent(), whatIf.joinersPercent(), whatIf.cancellationsPercent(), null);
                changed.add(series(group.getKey(), inputs, packs, here, basis.frame()));
            }
        }
        if (openingCurrency != null && !byCurrency.containsKey(openingCurrency)) {
            Inputs empty =
                    basis.inputs(new Schedules(List.of(), 0, 0), basis.past().history(List.of()));
            changed.add(series(openingCurrency, empty, 0, whatIf, basis.frame()));
        }
        return new Totals(totals, changed, memberships);
    }

    /** One location's own forecast. One with no history is renewals only. */
    private static ForecastLocationDto location(
            Basis basis, String locationId, OrganisationLocation location, boolean history) {
        Schedules schedules = basis.schedules(List.of(locationId));
        Frame frame = basis.frame();
        Inputs inputs = history
                ? basis.inputs(schedules, basis.past().history(List.of(locationId)))
                : new Inputs(
                        frame.months(),
                        frame.share(),
                        schedules.cohorts(),
                        Rates.none(),
                        basis.past().history(List.of()),
                        0,
                        true);
        return new ForecastLocationDto(
                locationId,
                location == null ? null : location.getName(),
                currency(location),
                !history,
                frame.rows(ForecastMaths.project(inputs, WhatIf.NONE)));
    }

    private ForecastBasisDto basisDto(Basis basis, List<String> withHistory, int memberships, int window) {
        int frozen = (int) mongoTemplate.count(
                Query.query(Criteria.where("soldAtLocationId")
                        .in(withHistory)
                        .and("state")
                        .is(Membership.FROZEN)),
                Membership.class);
        double joiners = basis.renewalsOnly()
                ? 0
                : recentMean(basis.past().history(withHistory).joins());
        return new ForecastBasisDto(
                memberships,
                frozen,
                (int) Math.round(basis.rates().overall() * 10_000),
                Math.round(joiners * 10) / 10.0,
                window);
    }

    private static ForecastSeriesDto series(String currency, Inputs inputs, long packs, WhatIf whatIf, Frame frame) {
        return new ForecastSeriesDto(
                currency, inputs.joinerValue(), packs, frame.rows(ForecastMaths.project(inputs, whatIf)));
    }

    private static List<ForecastMonthDto> monthRows(
            Projection projection, List<YearMonth> months, LocalDate end, boolean lastMonth) {
        YearMonth endMonth = YearMonth.from(end);
        List<ForecastMonthDto> rows = new ArrayList<>();
        for (int index = 0; index < months.size(); index++) {
            YearMonth month = months.get(index);
            rows.add(new ForecastMonthDto(
                    month.toString(),
                    projection.expected()[index],
                    projection.low()[index],
                    projection.high()[index],
                    lastMonth && month.isAfter(endMonth)));
        }
        return rows;
    }

    /** The mean of the last {@value ForecastMaths#WINDOW} months, as the projection reads them. */
    private static double recentMean(double[] values) {
        int window = Math.min(ForecastMaths.WINDOW, values.length);
        double sum = 0;
        for (int index = values.length - window; index < values.length; index++) {
            sum += values[index];
        }
        return window == 0 ? 0 : sum / window;
    }

    // --- schedules ---

    /**
     * @param cohorts the memberships' charges, grouped by plan and tenure
     * @param count the memberships with a schedule
     * @param joinerValue their average monthly price: what a joiner is expected to bring
     */
    private record Schedules(List<Cohort> cohorts, int count, long joinerValue) {}

    private static Schedules schedules(
            List<String> locationIds,
            Map<String, List<Membership>> runningAt,
            Map<String, MembershipPlan> plans,
            LocalDate today,
            List<YearMonth> months) {
        Map<String, Cohort> byKey = new LinkedHashMap<>();
        int count = 0;
        double monthly = 0;
        for (String locationId : locationIds) {
            for (Membership membership : runningAt.getOrDefault(locationId, List.of())) {
                MembershipPlan plan = plans.get(membership.getPlanId());
                Integer price = scheduledPrice(membership, plan, locationId);
                if (price == null) {
                    continue;
                }
                int tenure = membership.getStartsOn() == null
                        ? 0
                        : (int) Math.max(0, ChronoUnit.MONTHS.between(membership.getStartsOn(), today));
                Cohort cohort = byKey.computeIfAbsent(
                        plan.getId() + "|" + tenure, key -> new Cohort(plan.getId(), tenure, new long[months.size()]));
                charge(cohort.charges(), membership, plan, price, today, months);
                count++;
                monthly += monthlyPrice(plan, price);
            }
        }
        return new Schedules(new ArrayList<>(byKey.values()), count, count == 0 ? 0 : Math.round(monthly / count));
    }

    /** @return the plan's price at the location when the membership renews on a schedule, else null */
    private static Integer scheduledPrice(Membership membership, MembershipPlan plan, String locationId) {
        if (plan == null
                || !MembershipPlan.RECURRING.equals(plan.getKind())
                || plan.getPeriod() == null
                || membership.getNextBillingOn() == null) {
            return null;
        }
        return price(plan, locationId);
    }

    /** Adds each charge from today to the last month, while the membership has not ended. */
    private static void charge(
            long[] charges,
            Membership membership,
            MembershipPlan plan,
            int price,
            LocalDate today,
            List<YearMonth> months) {
        LocalDate last = months.getLast().atEndOfMonth();
        LocalDate due = membership.getNextBillingOn();
        while (due.isBefore(today)) {
            due = next(plan, due);
        }
        while (!due.isAfter(last) && (membership.getEndsOn() == null || !due.isAfter(membership.getEndsOn()))) {
            charges[months.indexOf(YearMonth.from(due))] += price;
            due = next(plan, due);
        }
    }

    private static double monthlyPrice(MembershipPlan plan, int price) {
        return switch (plan.getPeriod()) {
            case MembershipPlan.WEEK -> price * 52.0 / 12;
            case MembershipPlan.YEAR -> price / 12.0;
            default -> price;
        };
    }

    /** The billing run's next period: a week, a month or a year on. */
    private static LocalDate next(MembershipPlan plan, LocalDate due) {
        return switch (plan.getPeriod()) {
            case MembershipPlan.WEEK -> due.plusWeeks(1);
            case MembershipPlan.YEAR -> due.plusYears(1);
            default -> due.plusMonths(1);
        };
    }

    private static Integer price(MembershipPlan plan, String locationId) {
        if (plan.getPrices() == null) {
            return null;
        }
        return plan.getPrices().stream()
                .filter(price -> locationId.equals(price.locationId()))
                .map(PlanPrice::amount)
                .findFirst()
                .orElse(null);
    }

    // --- history ---

    /**
     * Each full month of history, per location: memberships at its start and cancellations through the catalogue's
     * {@code activeAtStart} and {@code cancellations}, joins through {@code joins}, and class-pack and drop-in revenue
     * through {@code revenue}.
     */
    private record Past(
            List<YearMonth> months,
            List<Map<String, Integer>> active,
            List<Map<String, Integer>> cancelled,
            List<Map<String, Integer>> joins,
            List<Map<String, Long>> packs,
            List<Observation> observations) {
        History history(List<String> locationIds) {
            int size = months.size();
            double[] churn = new double[size];
            double[] joined = new double[size];
            double[] packRevenue = new double[size];
            for (int index = 0; index < size; index++) {
                int atStart = 0;
                int gone = 0;
                for (String locationId : locationIds) {
                    atStart += active.get(index).getOrDefault(locationId, 0);
                    gone += cancelled.get(index).getOrDefault(locationId, 0);
                    joined[index] += joins.get(index).getOrDefault(locationId, 0);
                    packRevenue[index] += packs.get(index).getOrDefault(locationId, 0L);
                }
                churn[index] = atStart == 0 ? Double.NaN : (double) gone / atStart;
            }
            return new History(months, churn, joined, packRevenue);
        }
    }

    private Past past(List<String> locationIds, YearMonth current, int read, int window) {
        List<YearMonth> months = new ArrayList<>();
        List<Map<String, Integer>> active = new ArrayList<>();
        List<Map<String, Integer>> cancelled = new ArrayList<>();
        List<Map<String, Integer>> joins = new ArrayList<>();
        List<Map<String, Long>> packs = new ArrayList<>();
        List<Observation> observations = new ArrayList<>();
        if (locationIds.isEmpty()) {
            return new Past(months, active, cancelled, joins, packs, observations);
        }
        Map<String, MembershipPlan> plans = plans();
        for (int back = read; back >= 1; back--) {
            YearMonth month = current.minusMonths(back);
            LocalDate from = month.atDay(1);
            LocalDate to = month.atEndOfMonth();
            months.add(month);
            MetricPeriod period = metrics.period(Metric.ACTIVE_AT_START, locationIds, from, to);
            List<Membership> atStart = memberships(metrics.records(Metric.ACTIVE_AT_START, period));
            List<Membership> gone = memberships(metrics.records(Metric.CANCELLATIONS, period));
            Set<String> goneIds = gone.stream().map(Membership::getId).collect(Collectors.toSet());
            active.add(countBy(
                    atStart.stream().map(Membership::getSoldAtLocationId).toList()));
            cancelled.add(
                    countBy(gone.stream().map(Membership::getSoldAtLocationId).toList()));
            joins.add(countBy(metrics.records(Metric.JOINS, period).stream()
                    .map(Member.class::cast)
                    .map(Member::getHomeLocationId)
                    .toList()));
            Map<String, Long> packRevenue = new HashMap<>();
            for (RevenuePart part : metrics.revenueParts(metrics.period(Metric.REVENUE, locationIds, from, to))) {
                MembershipPlan plan = plans.get(part.planId());
                if (plan != null && PACK_KINDS.contains(plan.getKind())) {
                    packRevenue.merge(part.locationId(), part.amount(), Long::sum);
                }
            }
            packs.add(packRevenue);
            if (back <= window) {
                for (Membership membership : atStart) {
                    int tenure = membership.getStartsOn() == null
                            ? 0
                            : (int) Math.max(0, ChronoUnit.MONTHS.between(membership.getStartsOn(), from));
                    observations.add(
                            new Observation(membership.getPlanId(), tenure, goneIds.contains(membership.getId())));
                }
            }
        }
        return new Past(months, active, cancelled, joins, packs, observations);
    }

    private static <T> Map<T, Integer> countBy(List<T> keys) {
        Map<T, Integer> counts = new HashMap<>();
        for (T key : keys) {
            if (key != null) {
                counts.merge(key, 1, Integer::sum);
            }
        }
        return counts;
    }

    /** A location has history when it took a payment, or a membership started there, before this month. */
    private boolean hasHistory(String locationId, LocalDate monthStart, Map<String, ZoneId> zones) {
        ZoneId zone = zones.getOrDefault(locationId, FALLBACK_ZONE);
        boolean paid = mongoTemplate.exists(
                Query.query(Criteria.where("locationId")
                        .is(locationId)
                        .and("status")
                        .is(Payment.SUCCEEDED)
                        .and("at")
                        .lt(monthStart.atStartOfDay(zone).toInstant())),
                Payment.class);
        return paid
                || mongoTemplate.exists(
                        Query.query(Criteria.where("soldAtLocationId")
                                .is(locationId)
                                .and("startsOn")
                                .lt(monthStart)),
                        Membership.class);
    }

    /** Full months from the first succeeded payment's month to the month before this one. */
    private int historyMonths(List<String> locationIds, YearMonth current, ZoneId zone) {
        if (locationIds.isEmpty()) {
            return 0;
        }
        Query first = Query.query(Criteria.where("locationId")
                        .in(locationIds)
                        .and("status")
                        .is(Payment.SUCCEEDED)
                        .and("at")
                        .lt(current.atDay(1).atStartOfDay(zone).toInstant()))
                .with(Sort.by(Sort.Direction.ASC, "at"))
                .limit(1);
        Payment payment = mongoTemplate.findOne(first, Payment.class);
        if (payment == null || payment.getAt() == null) {
            return 0;
        }
        YearMonth since = YearMonth.from(payment.getAt().atZone(zone));
        return (int) Math.max(0, ChronoUnit.MONTHS.between(since, current));
    }

    // --- reading ---

    private List<Membership> running(List<String> locationIds) {
        return mongoTemplate.find(
                Query.query(Criteria.where("soldAtLocationId")
                        .in(locationIds)
                        .and("state")
                        .in(RUNNING)),
                Membership.class);
    }

    private Map<String, MembershipPlan> plans() {
        return mongoTemplate.findAll(MembershipPlan.class).stream()
                .collect(Collectors.toMap(MembershipPlan::getId, plan -> plan));
    }

    private Map<String, OrganisationLocation> locations(List<String> locationIds) {
        return mongoTemplate
                .find(Query.query(Criteria.where("_id").in(locationIds)), OrganisationLocation.class)
                .stream()
                .collect(Collectors.toMap(OrganisationLocation::getId, location -> location));
    }

    private static String currency(OrganisationLocation location) {
        return location == null || location.getCurrency() == null ? "EUR" : location.getCurrency();
    }

    private FinancialYearEnd yearEnd() {
        OrganisationSettings settings = mongoTemplate.findById(OrganisationIds.SETTINGS, OrganisationSettings.class);
        return settings == null || settings.getFinancialYearEnd() == null
                ? FinancialYearEnd.DEFAULT
                : settings.getFinancialYearEnd();
    }

    private static List<Membership> memberships(List<?> records) {
        return records.stream().map(Membership.class::cast).toList();
    }

    /** Replaces today's forecast for the same locations. */
    private void keep(ForecastDto forecast) {
        String key = String.join(",", forecast.locationIds());
        Forecast kept = Forecast.builder()
                .madeOn(forecast.madeOn())
                .locationKey(key)
                .locationIds(new ArrayList<>(forecast.locationIds()))
                .throughMonth(forecast.throughMonth())
                .historyMonths(forecast.historyMonths())
                .uncertain(forecast.uncertain())
                .basis(forecast.basis())
                .totals(new ArrayList<>(forecast.totals()))
                .madeAt(clock.instant())
                .build();
        Query sameDay = Query.query(Criteria.where("madeOn")
                .is(forecast.madeOn())
                .and("locationKey")
                .is(key));
        try {
            mongoTemplate.findAndReplace(
                    sameDay, kept, FindAndReplaceOptions.options().upsert());
        } catch (DuplicateKeyException raced) {
            // Two first reads of the day raced on the unique index: the other inserted, so replace theirs.
            mongoTemplate.findAndReplace(
                    sameDay, kept, FindAndReplaceOptions.options().upsert());
        }
    }

    // --- scope ---

    /** The named locations, or every open location the caller works at. Unknown or closed is 404, checked first. */
    private List<String> scope(List<String> locationIds) {
        Set<String> open = featureFlags.locations().keySet();
        StaffAccess access = StaffAccess.current().orElseThrow(ApiProblems::forbidden);
        if (locationIds != null && !locationIds.isEmpty()) {
            for (String locationId : locationIds) {
                if (!open.contains(locationId)) {
                    throw ApiProblems.notFound();
                }
            }
            for (String locationId : locationIds) {
                if (!access.canReach(locationId)) {
                    throw ApiProblems.forbiddenLocation();
                }
            }
            return locationIds.stream().distinct().sorted().toList();
        }
        return open.stream().filter(access::canReach).sorted().toList();
    }
}
