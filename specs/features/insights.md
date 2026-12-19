# Feature: Insights

**Status**: Living for the dashboard (spec 010 slice S5, `#9280`–`#9283`), reports (slice S10, `#9290`, `#9291`, `#9293`) attendance analytics (slice S10, `#9300`, `#9301`) and revenue forecasting (slice S11, `#9310`–`#9312`). Member insights and the agents (`#9292`, `#9302`, `#9313`) are not built. Design record: [specs/010-gym-management-insights/](../010-gym-management-insights/spec.md). Decision: [ADR-0034](../../docs/adr/0034-insights-fixed-rules-over-rollups.md) (proposed).
**Database**: `metricRollups` ([metric-rollup.md](../database-contracts/metric-rollup.md)), `reportSchedules` ([report-schedule.md](../database-contracts/report-schedule.md)), `forecasts` ([forecast.md](../database-contracts/forecast.md)); the financial year end is on `OrganisationSettings` ([organisation-settings.md](../database-contracts/organisation-settings.md)). The dashboard and reports read `members`, `memberships`, `membershipPlans`, `classes`, `classSessions`, `attendance`, `invoices` and `payments` ([gym.md](gym.md)).
**API**: `GET /api/v1/dashboard/admin`, `GET /api/v1/dashboard/admin/figure/{key}`; `GET /api/v1/report/admin/{report}`, `GET /api/v1/report/admin/{report}/export`, `GET /api/v1/report/admin/drilldown`, `GET`, `POST /api/v1/report/admin/schedule`, `DELETE /api/v1/report/admin/schedule/{id}`; `GET /api/v1/attendance-analytics/admin/peak-hours`, `GET /api/v1/attendance-analytics/admin/classes`; `GET`, `POST /api/v1/forecast/admin`, and `PUT /api/v1/organisation/admin/financial-year-end`. Served surface: [specs/stc/insights/contract.yaml](../stc/insights/contract.yaml).
**SPA routes**: `/admin/dashboard`, shown while `Dashboard` is on to every staff role. While `Dashboard` is off, `/admin/dashboard` leads to the sales dashboard at `/admin/shop/dashboard` when `Merch` is on ([admin.md](admin.md)), which a coach or the front desk may not open, as before slice S5; otherwise it lands on the default page, as an absent tab does (`#8005`). `/admin/reports` while `Reporting` is on and `/admin/attendance-analytics` while `AttendanceAnalytics` is on, both for an owner or a manager only. `/admin/forecast` while `RevenueForecasting` is on, for an owner or a manager; only the owner sets the financial year end there.
**Feature flags**: `Dashboard`, `Reporting`, `AttendanceAnalytics` and `RevenueForecasting` each gate their routes: off is 404 ahead of authentication. Each is switched for the whole organisation. Each figure also follows the feature that owns its records, at each location: `Gym` (members, memberships, trials, classes), `Attendance` (check-ins, peak hours, class fill), `Booking` (places booked), `Billing` (revenue, failed payments, the forecast). `RevenueForecasting` needs `Billing` (FR-004).
**Acceptance**: `bjjeire-tests/specs/features/insights.md` (`#9280`–`#9283`, `#9290`, `#9291`, `#9293`, `#9300`, `#9301`, `#9310`, `#9311` planned)
**Requirements**: `bjjeire/requirements` · platform epic (`#9280`–`#9283`, `#9290`, `#9291`, `#9293`, `#9300`, `#9301`, `#9310`–`#9312`; provisional ids). Overlay: [specs/stc/insights/](../stc/insights/spec.md)

An owner, a manager, a coach or the front desk opens one screen that says where the gym stands today, at the locations they work at. Each figure leads to the records behind it. An owner or a manager also opens reports on revenue, retention and attendance for any period, exports them, has them mailed on a schedule, and sees when members come and which classes fill. They also see where income lands by the financial year end, and try changes against it.

## User Story 9 — An owner sees where the gym stands today (P1)

1. **`#9280`**: **Given** an owner, **When** they open the dashboard, **Then** they see today's classes with bookings or check-ins, active members, new members and trials this week, and the last seven days of check-ins. Revenue this month against last month, and failed payments this month, appear when Billing is on.
2. **`#9281`**: **Given** a figure on the dashboard, **When** the owner selects it, **Then** they see the members, classes, check-ins or payments behind it, and the counts match. For revenue, the payments' amounts add up to the figure.
3. **`#9282`**: **Given** a manager scoped to some locations, or a coach, **When** they open the dashboard, **Then** they see only their locations, and coaches and front desk see no money figures (spec 007 roles).
4. **`#9283`**: **Given** a feature is off, **When** the dashboard loads, **Then** its figures are left out without error.

### Figures

Each figure is a versioned rule in the metric catalogue (ADR-0034). The figure and the list behind it read the same rule, so they cannot disagree. A figure carries its rule's version, and so does its list.

| Key | Figure | Rule | Feature |
|---|---|---|---|
| `sessions` | Classes today | Sessions that start today and are not cancelled | `Gym` |
| `checkIns` | Check-ins today | Attendance recorded for today | `Attendance` |
| `activeMembers` | Active members | Members whose state is active, at their home location | `Gym` |
| `newMembers` | New members this week | Members added since Monday who are not erased | `Gym` |
| `newTrials` | Trials this week | Memberships still on trial that started since Monday | `Gym` |
| `revenue` | Revenue this month | Succeeded payments from the 1st to today, once per currency, with last month's whole total beside it | `Billing` |
| `failedPayments` | Failed payments this month | Failed payments from the 1st to today | `Billing` |

"Today", "since Monday" and "the 1st" are read at midnight where each location is. Members drifting arrive with Member insights (slice S12). Until then no such figure is shown.

### Who sees what

- Every staff role may open the dashboard. Without a location, it covers every open location the caller works at: all of them for an owner. An unknown or closed location is 404, checked first. A named open location the caller does not work at is 403 `reason` `location`.
- Revenue and failed payments go only to roles with `MONEY_FIGURES` (owner, manager). For a coach or the front desk they are left out of the dashboard, and their lists are 403 `reason` `role`.
- A figure counts only the locations in scope where its feature is on. A figure whose feature is off at every location in scope is left out of the response, never shown as zero, and its list is 404. With every such feature off, the screen says how to switch them on.
- A session shows its check-ins only where Attendance is on, and its places booked only where Booking is on.

### The lists behind the figures

`GET /api/v1/dashboard/admin/figure/{key}` returns the records a figure counts, with `count`. For revenue it also returns `total`, the sum of the payments' amounts, when they are all in one currency; with several currencies and none asked for, `total` is left out. `currency` limits a money list to one currency, and `previous=true` reads last month instead of this month. An unknown key is 404.

### Check-ins over the last seven days

The chart reads daily rollups (`metricRollups`). Each location contributes the seven days ending on its own today, added by how many days ago they were, so a location already on another date is not shifted. Each check-in recounts that day at its location, and a once-only nightly sweep recounts the last three days everywhere, so a missed recount heals by the next morning. A recount from the records always gives the same value as the listener left.

## User Story 10 — An owner reads reports (P2)

1. **`#9290`**: **Given** Reporting is on, **When** an owner opens reports, **Then** they can view revenue (by plan, location, item and payment method), retention (joins, cancellations, churn rate, how long members stay, retention by join month) and attendance, for a chosen period and locations. Each figure leads to the records behind it, and the counts match (FR-081).
2. **`#9291`**: **Given** any report, **When** the owner exports it or schedules it, **Then** they get a spreadsheet file, or an email with it on the chosen day, holding only what that person may see.
3. **`#9293`**: **Given** a report the person may not see (a coach asks for revenue), **When** they ask, **Then** they're told it's outside their role, and given nothing.

`#9292` (plain-language questions) arrives with the agents in slice S13.

### Reports and their figures

A report covers a period, `from` to `to` inclusive (local days, at most 366 days), and a set of locations: every open location the caller works at, or the ones named. Each location is read in its own time zone. Every figure is a versioned rule in the metric catalogue, and its list reads the same rule.

| Report | Key | Figure | Rule | Feature |
|---|---|---|---|---|
| `revenue` | `revenue` | Revenue | Succeeded payments in the period, once per currency, split by `plan`, `location`, `item` or `method` (`dimension`, default `location`) | `Billing` |
| `retention` | `joins` | Joins | Members added in the period who are not erased | `Gym` |
| `retention` | `cancellations` | Cancellations | Memberships, past their trial, that were cancelled in the period (`cancelledOn`) | `Gym` |
| `retention` | `activeAtStart` | Memberships at the start | Memberships, not on trial now, that began before the period and had not ended or been cancelled before it. A finished membership with no day at all is not counted | `Gym` |
| `retention` | `churnRate` | Churn rate | `cancellations` ÷ `activeAtStart`, in basis points (1 % = 100), rounded down; 0 with no memberships at the start | `Gym` |
| `retention` | `averageMembershipDays` | How long members stay | For ended or cancelled memberships whose last day (`endsOn`, else `cancelledOn`) falls in the period, the average days from `startsOn` to that last day, rounded down. A membership still under notice waits for its last day | `Gym` |
| `retention` | `retentionByJoinMonth` | Retention by join month | Members who joined in the period, by the month they joined (`count`), and how many are active now (`value`) | `Gym` |
| `attendance` | `checkIns` | Check-ins | Attendance whose session day is in the period, by location | `Attendance` |

Revenue by plan and by item splits each payment across its invoice's lines in proportion to each line's amount, rounded so the parts add up to the payment exactly. A hand payment, which has no invoice, counts wholly as its membership's plan and the item `membership`. An item is the invoice line's kind (`membership`, `signUpFee`, `privateLesson`, `lateFee`), or for a desk sale its line's description. A part with no plan is the plan `none`; a payment that names no method counts as the method `other`. Refunds are not taken off. Revenue reads payments with Billing on or off at the time they were taken, at the locations where Billing is on now.

Each report row carries `metric`, `version`, `value`, `count` (the records behind it) and, where it has one, `dimension`, `key`, `label`, `currency` and `base` (the churn rate's memberships at the start). A revenue row's `value` is an amount in the currency's minor unit and equals the sum of its list's amounts; every other row's `count` equals its list's `count`. The churn rate's list is the cancellations; a join month's list is the members who joined that month, each with their state.

`GET /api/v1/report/admin/drilldown?metric=&from=&to=` with the report's `locationId`s, and `dimension`, `key` and `currency` for a revenue row or `key` for a join month, returns the records behind one row with `count`, and for revenue `total`.

A report whose features are off at every location in scope is 404, as its list is. An unknown report or metric is 404. A `to` before `from`, or a period longer than 366 days, is 400.

### Export

`GET /api/v1/report/admin/{report}/export` takes the same parameters and returns `text/csv`, UTF-8 with a byte-order mark so spreadsheet apps keep accented names, named `<report>-<from>-<to>.csv`. It holds one line per report row: metric, dimension, key, label, value, count, base, currency. It holds only what the same request would show on screen.

### Scheduled emails

An owner or a manager saves a schedule: a name, a report (`revenue`, `retention` or `attendance`, and for revenue its dimension), the locations (none named means every location each recipient works at), the staff who receive it, and `weekly` on a weekday (1 Monday to 7 Sunday) or `monthly` on a day (1 to 28). Recipients must be active staff with an email address. A manager may name only their own locations and only themselves as the recipient (403 `reason` `role` otherwise).

A once-only sweep, each day at 06:00 UTC, sends every schedule due that day (the UTC date) that has not been sent for the period. A weekly schedule sends the last full week, Monday to Sunday; a monthly one the last full month. Each recipient's own role and locations are applied at send time: a manager receives only their locations, and a recipient who may no longer read reports, or whose role sees no money for a revenue report, or who reaches none of the locations, is skipped. Each mail carries the CSV as an attachment. A schedule is sent at most once per period, however many copies of the sweep run. A schedule or recipient that fails is logged and skipped, and the others still go; the failed period is not sent again. Deleting a schedule stops it.

### Who sees what

- Reports are for an owner or a manager (`REPORT_VIEW`). A coach or the front desk gets 403 `reason` `role` for every report route, revenue included, with no figures.
- Revenue also needs `MONEY_FIGURES`.
- An unknown or closed location is 404, checked first; a named open location the caller does not work at is 403 `reason` `location`.

## User Story 11 — An owner sees attendance patterns (P2)

1. **`#9300`**: **Given** Attendance analytics is on and attendance history, **When** an owner opens it, **Then** they see attendance by hour and weekday for each location, and how it changes over time.
2. **`#9301`**: **Given** classes with a capacity or a usual size, **When** the owner views class trends, **Then** they see each class's average fill, its trend, and which classes fill and which run under a chosen level.

`#9302` (timetable suggestions) arrives with the agents in slice S13.

### Peak hours

`GET /api/v1/attendance-analytics/admin/peak-hours?from=&to=` (at most 366 days) returns, for each location in scope where Attendance is on, a cell per weekday (1 Monday to 7 Sunday) and hour (0 to 23, local time of the check-in) with the check-ins counted there, and the check-ins of each month in the period, oldest first. It reads the `checkInsByHour` rollups, daily and monthly, so a year reads quickly. The screen shows a heatmap per location, with the busiest cell called out in words as well as by shade.

### Which classes fill

`GET /api/v1/attendance-analytics/admin/classes?from=&to=&below=25&fills=80` lists each class at the locations in scope where Attendance is on, with its sessions in the period that have started and were not cancelled. A session's fill is its check-ins against its places: the session's capacity, else the class's capacity, else the class's usual size (`usualSize`, set on the class). A class's average fill is the average of its sessions' fills, as a whole percentage, rounded down. Its trend is the average fill per ISO week, oldest first. A class at or above `fills` % is `fills`; under `below` % is `under`; otherwise `between`. A class with neither a capacity nor a usual size is listed with its check-ins and no fill, and is not judged. `below` defaults to 25 and `fills` to 80, each 1 to 100, and `below` must be under `fills`.

### Who sees what

Attendance analytics is for an owner or a manager (`REPORT_VIEW`), scoped to their locations as reports are.

### Rollups and compaction

Each check-in recounts that day's `checkIns` and `checkInsByHour` at its location; the nightly sweep recounts the last three days. Each night the sweep also compacts: every full month whose last day is more than 90 days ago is recounted from the records into monthly rollups, keeping the hour and weekday, and that month's daily rollups are deleted. Monthly totals equal the daily ones they replace. Peak hours over a period that starts or ends inside a compacted month count that whole month. A check-in recorded later for a day already compacted recounts its month, so it is counted once. The sweep also builds the hour rollups for check-ins recorded before any existed at the location (history from before slice S10), so peak hours cover the whole attendance history from the first night after the upgrade.

### Cancellations made before the cancel day was stored

Memberships cancelled before slice S10 carry no `cancelledOn`. At startup the API dates each one once: a membership under notice by its last day less the plan's notice, any other by the day of its last audited change, else its last day. A trial cancelled during its trial stays undated, because it is not a cancellation. A finished membership that none of these can date is left out of memberships at the start and of cancellations.

## User Story 12 — An owner sees where income lands by year-end (P3)

1. **`#9310`**: **Given** Revenue forecasting and Billing are on, **When** an owner opens the forecast, **Then** they see expected revenue per month to the organisation's financial year end (31 December unless the owner set another), a low and high range, and what it is based on.
2. **`#9311`**: **Given** less than three months of billing history, **When** the owner opens the forecast, **Then** they're told the forecast is uncertain and why, and see a forecast from scheduled renewals only.
3. **`#9312`**: **Given** the forecast, **When** the owner tries a change (price change, more joiners, lower cancellations, a new location), **Then** they see the effect beside the base forecast, and nothing changes in billing.

`#9313` (why the forecast moved) arrives with the agents in slice S13.

### The financial year end

The organisation's financial year ends on a month and day the owner sets with `PUT /api/v1/organisation/admin/financial-year-end` (`month`, `day`, `version`; `ORGANISATION_MANAGE`, so the owner only). Until it is set, it is 31 December. A day the month does not have every year, 29 February included, is 400; a stale version is 409. The owner's settings read, `GET /api/v1/organisation/admin`, carries it as `financialYearEnd` (`month`, `day`). The forecast page offers the owner a form for it.

### The forecast

`GET /api/v1/forecast/admin` (repeatable `locationId`; without it, every open location the caller works at) returns one row per month from this month to the month of the next financial year end on or after today. Today is the first location's day in its own time zone. In the year end's own month, the forecast runs to the end of the next financial year, and each month after this one is marked `nextYear`. Only locations where Billing is on are forecast; with none in scope it is 404.

A location has **history** when it took a succeeded payment, or a membership started there, before this month. The **history months** are the full months from the first succeeded payment's month to last month. Each month's `expected` revenue, in the currency's minor unit, adds three parts:

- **Renewals.** Each running membership (trial, active, cancelling, past due) on a recurring plan is charged its plan's price at its location on its own schedule: from its next billing day, rolled forward past today, every week, month or year, while it has not ended (`endsOn`). Each charge is weighted by the chance the membership is still running: the organisation's monthly cancellation rate for its plan and tenure band (under 3 months, 3 to 11, a year or more), worked out from the last 12 months of memberships at each month's start and the cancellations among them. A plan's band seen fewer than 10 times uses the band over every plan, and a band seen fewer than 10 times uses the rate over every plan. Frozen memberships bring nothing until they resume.
- **Joiners.** The monthly average of joins over the last 12 months, each bringing the average monthly price of the location's running memberships, and each cancelling at the rates of a new member. With 24 months of history, each calendar month's joiners are weighted by that month's share over the last two years.
- **Class packs and drop-ins.** Their monthly average revenue over the last 12 months.

This month counts only the part still to come: charges due from today, and the share of the month left for joiners and packs. Desk sales, private lessons and fees are not forecast. Joins, cancellations, memberships at a month's start and revenue are the metric catalogue's own figures, as the reports show them.

The range, `low` and `high`, is the 10th and 90th percentile of 1,000 bootstrap resamples, drawn from a fixed seed so the same records always give the same forecast. Each resample redraws the history months, then draws each forecast month's cancellation rate, joiners and pack revenue from that redraw, with a small kernel's noise added (a smoothed bootstrap, Silverman's width). `low` is never above `expected`, nor `high` below it.

The answer also carries `basis` (memberships renewing, frozen memberships, the monthly cancellation rate in basis points, joiners a month, and the months the averages read), and per currency the joiner value and pack revenue a month. Locations with history are added into one `totals` series per currency; `locations` holds each location's own series.

Each read keeps the forecast as made that day for the same locations (`forecasts`), replacing an earlier one that day, so it can be checked against what came in.

### A short history

Under three history months, the forecast is `uncertain` with the reason `historyShort`: it counts scheduled renewals only, with no cancellations, joiners or packs, and its range is the figure itself. The page says so.

### A location opened this month

A location with no history is shown on its own under `locations` with `noHistory`, from its scheduled renewals only, and is left out of the totals.

### What-ifs

`POST /api/v1/forecast/admin` takes `locationIds` and any of `pricePercent` (-50 to 100: prices from next month), `joinersPercent` (-100 to 200), `cancellationsPercent` (-100 to 200: the cancellation rates) and `newLocation` (`opensIn` `yyyy-MM`, `joinersPerMonth` 1 to 1000, `monthlyPrice` in minor units, `currency`). It returns the base forecast with `whatIf` beside it: the changes and the totals under them. A new location's members join from its opening month at its price and cancel at a new member's rates, in the series of its currency. Nothing is kept: no invoice, membership, plan or forecast changes, so it is safe to repeat. A value out of range is 400.

### Who sees what

The forecast is for an owner or a manager (`MONEY_FIGURES`). A coach or the front desk gets 403 `reason` `role`. A manager sees only their locations: a named location they do not work at is 403 `reason` `location`; an unknown or closed one is 404.

### How well it works

SC-006 is held at T1: 200 simulated gyms with a year of billing each, and the actual revenue of the next three months falls in the range 83 % of the time (the bar is 80 %). With only nine months of history it is about 80 %.

## Edge cases

- An organisation of 20,000 members and 200 locations gets its dashboard in under 3 seconds (SC-005).
- A report or export over a year at 200 locations reads monthly rollups for attendance patterns and indexed records for the rest.
- A recipient removed from staff, or whose role changed, is checked again at send time.
- A location in another time zone is read on its own day.
- A trial that has turned into a membership is no longer counted as a trial.
- A session with no capacity shows "No limit".
- The forecast is opened in the last month of the financial year: it shows the rest of this month and the whole of the next financial year, marked.
- A location opened this month: its forecast is shown separately, marked as having no history.
- A membership past due: its overdue invoice is not forecast again; its schedule continues from its next billing day after today.

## Out of scope

- Members drifting (slice S12) and the agents (slice S13), including plain-language report questions (`#9292`), timetable suggestions (`#9302`) and why the forecast moved (`#9313`).
- Forecasting discounts, tax added on top of prices, desk sales, private lessons and fees. Renewals use the plan's price at the location.
- A frozen membership's resume day: a freeze has none, so it brings nothing to the forecast.
- XLSX files: exports are CSV (research R12).
- Trends by coach and the attendance analytics drill-down to single check-ins: the class list and the peak-hours cells carry their counts only.
- Choosing one location on the dashboard. The API takes `locationId`; the dashboard shows every location the caller works at. Reports and attendance analytics have a location picker, listing the open locations the caller works at.
- Paging the lists behind the figures. A list returns every record the figure counts.
