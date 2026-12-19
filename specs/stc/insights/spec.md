---
feature: insights
ssot: specs/features/insights.md for the dashboard (slice S5), reports and attendance analytics (slice S10), the revenue forecast (slice S11) and member insights (slice S12); later slices stay in the design record specs/010-gym-management-insights/spec.md
database: specs/database-contracts/metric-rollup.md (S5, grain and compaction S10), report-schedule.md (S10), forecast.md and organisation-settings.md `financialYearEnd` (S11); member-health.md and member.md `insightsOptOut` (S12)
api_package: com.bjjeire.api.metrics, com.bjjeire.api.dashboard (S5), com.bjjeire.api.report, com.bjjeire.api.attendanceanalytics (S10), com.bjjeire.api.forecast (S11), com.bjjeire.api.memberhealth and the opt-out in com.bjjeire.api.member (S12)
spa: src/bjjeire-app/src/features/insights
acceptance: bjjeire-tests/specs/features/insights.md (#9280–#9283, #9290, #9291, #9293, #9300, #9301, #9310, #9311, #9320, #9321, #9324 planned)
status: S12
---

# STC: Insights

**Requirements**: `bjjeire/requirements` · platform epic, spec 010 Insights module (`#9280`–`#9324`; provisional: the epic and issues do not exist yet)

## User intent

Owners, managers and coaches see where the gym stands: one screen for today,
reports they can export and schedule, attendance patterns, revenue to the
financial year end, and who is thriving or drifting. Each Insights feature is
switched for the whole organisation (ADR-0032, proposed). Every figure comes
from fixed rules over the organisation's own records, and AI never produces one
(ADR-0034, proposed). Roles and locations limit what each person sees.

Design record: [specs/010-gym-management-insights/spec.md](../../010-gym-management-insights/spec.md).
The living spec, `specs/features/insights.md`, starts with slice S5. The
agents (`#9330`–`#9333`) are in the [gym overlay](../gym/spec.md#agents-slice-s13-every-gym-and-insights-feature).

**Owns** names the tier planned in `tasks.md`. "T6" means a journey is also
planned in `bjjeire-tests`. "AI safety" is the umbrella's PR-gating AI test set
(ADR-0030, still to be written).

## Acceptance criteria

### Dashboard (slice S5, flag `Dashboard`)

### `#9280` — Where the gym stands today (P1)

Given an owner,
When they open the dashboard,
Then they see today's classes with bookings or check-ins, active members, new members and trials this week, and members drifting. Revenue and failed payments appear when Billing is on. As built in S5, the last seven days of check-ins are shown too. As built in S12, members drifting shows while Member insights is on, to roles with `INSIGHTS_VIEW` only.

**Owns**: T2 IT (each figure from the metric catalogue). T1 the catalogue's rules and versions. T4 the page shows the figures, today's classes and the seven-day chart it is sent. T6 journey.

### `#9281` — Every figure leads to its list (P1)

Given a figure on the dashboard,
When the owner selects it,
Then they see the members, classes or payments behind it, and the counts match.

**Owns**: T2 IT (figure equals drill-down count, from one query definition; the daily rollup equals a rebuild). T4 selecting a figure lists its records. T6 journey.

### `#9282` — Only your locations; no money for coaches (P1)

Given a manager scoped to some locations, or a coach,
When they open the dashboard,
Then they see only their locations, and coaches and front desk see no money figures (spec 007 roles).

**Owns**: T2 IT (location scope; no money fields for coach or front desk). T4 the Dashboard tab for every role. T6 journey.

### `#9283` — Features that are off are left out (P1)

Given a feature is off,
When the dashboard loads,
Then its figures are left out without error.

**Owns**: T2 IT. T4 the page leaves out what it is not sent and says when nothing is on. T6 journey.

### Reporting (slice S10, flag `Reporting`)

### `#9290` — Revenue, retention and attendance reports (P2)

Given Reporting is on,
When an owner opens reports,
Then they can view revenue (by plan, location, item and payment method), retention (joins, cancellations, churn rate, how long members stay, retention by join month) and attendance, for a chosen period and locations.

**Owns**: T2 IT (each figure equals its drill-down count, FR-081). T1 the split of a payment across its lines, churn and membership length. T4 the page shows the rows it is sent, asks for the chosen period and split, and lists a row's records. T6 journey.

### `#9291` — Export and scheduled emails (P2)

Given any report,
When the owner exports it or schedules it,
Then they get a spreadsheet file, or an email with it on the chosen day, holding only what that person may see.

**Owns**: T2 IT (CSV in the caller's scope; each recipient's scope applied at send time; once per period). T4 the export downloads the same period; the schedule form saves who and when. T6 journey for the export.

### `#9292` — Plain-language questions (P2, slice S13)

Given the Reporting agent is on,
When an owner asks a question in plain language,
Then they get the answer with a table or chart, the period and locations it covers, and how it was worked out. Every figure comes from the platform's records, never estimated by the AI.

**Owns**: T1 (query-plan validation; the answer's figure equals the report's). AI quality tests are advisory, as ADR-0005 is for flakes. T6 journey.

### `#9293` — Questions outside a person's role (P2)

Given a question the person may not see the answer to (a coach asks about revenue),
When they ask,
Then they're told it's outside their role, and given nothing.

**Owns**: T2 IT (coach and front desk get no reports and no money metrics; managers only their locations). T4 no Reports tab or page for coach and front desk, no revenue without Billing, a manager schedules only to themselves and picks only their locations. The agent half is an AI safety test in S13. T6 journey.

### Attendance analytics (slice S10, flag `AttendanceAnalytics`)

### `#9300` — Peak hours (P2)

Given Attendance analytics is on and attendance history,
When an owner opens it,
Then they see attendance by hour and weekday for each location, and how it changes over time.

**Owns**: T2 IT (hour cells in each location's time zone; monthly totals; compaction keeps them). T4 the busiest hour in words and every cell's count. T6 journey.

### `#9301` — Which classes fill (P2)

Given classes with a capacity or a usual size,
When the owner views class trends,
Then they see each class's average fill, its trend, and which classes fill and which run under a chosen level.

**Owns**: T2 IT. T1 fill and status against the levels. T4 each class's fill, weeks and status in words; new levels are asked for. T6 journey.

### `#9302` — Timetable suggestions (P2, slice S13)

Given the Attendance agent is on,
When the owner asks for timetable suggestions,
Then they get proposed changes with the figures behind each one, and nothing changes on the timetable until they confirm.

**Owns**: T2 IT (suggestions are proposals carrying their figures). AI quality advisory. No T6.

### Revenue forecasting (slice S11, flag `RevenueForecasting`, needs `Billing`)

### `#9310` — Revenue to the financial year end (P3)

Given Revenue forecasting and Billing are on,
When an owner opens the forecast,
Then they see expected revenue per month to the organisation's financial year end (31 December unless the owner set another), a low and high range, and what it is based on.

**Owns**: T2 IT (runs to `financialYearEnd`, set by the owner only; in its last month shows the next year, marked; a location opened this month is shown on its own; owner and manager only, a manager for their locations; off is 404). T1 the projection: survival-weighted schedules, joiners with season, packs, rates by plan and tenure band, and the seeded range holding SC-006. T4 each month's figure, range and basis; next-year months marked; new locations apart; the owner's year-end form; no tab or page for a coach. T6 journey.

### `#9311` — A short history is flagged (P3)

Given less than three months of billing history,
When the owner opens the forecast,
Then they're told the forecast is uncertain and why, and see a forecast from scheduled renewals only.

**Owns**: T2 IT. T1 renewals only, with no range. T4 the uncertain notice. T6 journey.

### `#9312` — What-ifs (P3)

Given the forecast,
When the owner tries a change (price change, more joiners, lower cancellations, a new location),
Then they see the effect beside the base forecast, and nothing changes in billing.

**Owns**: T2 IT (invoices, memberships, plans and kept forecasts untouched). T1 each change against the same base. T4 the changes sent, and the effect beside the base. No T6.

### `#9313` — Why the forecast moved (P3, slice S13)

Given the forecasting agent is on,
When the owner asks why the forecast moved,
Then they get an explanation built from the same figures.

**Owns**: T2 IT (the explanation uses only forecast inputs). AI quality advisory. No T6.

### Member insights (slice S12, flag `MemberInsights`)

### `#9320` — Thriving, steady, drifting (P2)

Given Member insights is on,
When a coach or owner opens it,
Then they see members labelled thriving, steady or drifting, each with the reasons (attendance against their own usual, missed bookings, failed payments, freezes, time since last promotion).

**Owns**: T1 (label rules with their reasons). T2 the nightly run, the list, scope and roles, and the dashboard figure. T4 the page lists members by label with their reasons. T6 journey.

### `#9321` — A drafted message, sent only by a person (P2)

Given a drifting member,
When the coach opens them,
Then they see a drafted personal message that is sent only if a person sends it (umbrella FR-074).

**Owns**: T2 IT (a template draft in S12; AI drafting arrives in S13; nothing sent without a staff action). T4 the member's view shows the draft to copy, with no send. T6 journey.

### `#9322` — Under-18s are never labelled (P2)

Given a member under 18,
When health is worked out,
Then they are left out of labels and drafted messages (umbrella FR-078).

**Owns**: T1 (excluded before scoring; with no date of birth, a guardian or another payer means a child). T2 smoke: the run writes no record for a child, nor for a member joined online by someone else with no date of birth. No T6.

### `#9323` — How well the labels work (P2)

Given members who were labelled drifting,
When an owner looks back after 90 days,
Then they see how many cancelled, so they can judge how well the labels work.

**Owns**: T2 IT. T4 the page shows the count. No T6.

### `#9324` — Members are told, and can opt out (P2)

Given an adult member,
When they join,
Then the organisation's privacy notice tells them that staff see a health label worked out from their attendance, bookings and payments.
When they opt out in their settings,
Then they are left out of labels and drafted messages from the next calculation, and staff see only that they opted out.

**Owns**: T2 IT (opt-out excludes from the next run; staff see only "opted out"; opting back in restores). T4 the notice on the join page while Member insights is on, and the `/m/settings` opt-out. T6 journey. As built, the notice is SPA copy, so T4 owns it rather than T2.

## Executable contract

See [contract.yaml](contract.yaml). It describes the routes served so far (slices S5, S10, S11 and S12). Later routes arrive with the slice that serves them.

## Traceability

See [traceability.md](traceability.md). Every issue above has a row. Test and implementation paths stay "—" until the slice that builds the issue. Agents `#9330`–`#9333` are traced in the gym overlay.
