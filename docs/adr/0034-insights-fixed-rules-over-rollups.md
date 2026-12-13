# ADR-0034: Insights are fixed rules over per-tenant rollups, and AI never produces a figure

- **Status:** Proposed
- **Date:** 2026-12-13
- **Applies to:** the new `metrics` package (the metric catalogue, daily rollups per location, the nightly rebuild sweep), `dashboard`, `report`, `attendanceanalytics`, `forecast`, `memberhealth`, and every agent that answers a question with a figure (S13)
- **Extends:** umbrella research R17 ([specs/005-bjj-gym-platform/research.md](../../specs/005-bjj-gym-platform/research.md)), whose member-risk score this generalises. Design record: [specs/010-gym-management-insights/](../../specs/010-gym-management-insights/spec.md), research R4 and R5

## Context

Spec 010's Insights module covers the dashboard, reports, attendance analytics,
a revenue forecast and member health labels. It must meet these limits:

- **Speed.** The dashboard opens in under 3 seconds for 20,000 members and 200
  locations (SC-005).
- **Agreement.** Every figure leads to the list behind it, with matching
  counts (FR-081). A plain-language answer gives the same figure as the fixed
  report (SC-008).
- **Repeatability.** Figures, labels and forecasts come from fixed, repeatable
  rules, and AI must not produce a figure (FR-088, FR-093).
- **Cost.** AI cost stays under 10% of the plan's price (SC-009).
- **Isolation.** Data stays in the organisation's own database (ADR-0021,
  ADR-0022).

Computing a year of figures from 3 million attendance records on every page
load misses SC-005. A shared warehouse breaks isolation. Letting a model write
queries or estimate figures breaks repeatability, and lets a question read
another location's data.

## Decision

- **Rollups in the tenant database.** `metrics` keeps daily rollups per
  location. They cover attendance by session and hour, active members by plan,
  joins, cancellations and freezes, revenue by plan, item and method, refunds,
  and failed payments. Listeners on domain events update them. A nightly
  once-only sweep rebuilds the last 3 days, so a missed event heals itself.
  Daily rollups older than 90 days are compacted into monthly ones. A monthly
  rollup keeps the hour and weekday dimensions, so peak hours (`#9300`) still
  read a year back. Compaction must not collapse those dimensions into a single
  monthly total.
- **One metric catalogue.** Each reportable figure is a named, versioned
  definition, such as `activeMembers`, `churnRate`, `retentionByJoinMonth` or
  `avgFill`. Each lists its dimensions: period, location, plan, item, method,
  class and coach. The dashboard, reports, analytics and agents use the
  catalogue only. **A figure is never computed anywhere else.** A figure and
  its drill-down list come from the same definition, so their counts match.
- **Fixed rules for forecasts and labels.** The forecast projects each
  membership's own schedule (ADR-0033). It weights renewals by the
  organisation's own cancellation rate and adds expected joiners. The range is
  the 10th to 90th percentile of a seeded bootstrap. Under 3 months of history,
  it uses renewals only and is marked uncertain. Health labels (thriving,
  steady, drifting) come from attendance against the member's own baseline and
  stated risk and positive signals, and each label keeps its reasons. Members
  under 18 and members who opted out are excluded before scoring.
- **AI handles language only.** An agent turns a question into a **query plan**
  over the catalogue: metric names, dimensions, period and locations. Code
  validates the plan against the person's role and locations, runs it, and
  returns the figures. The model writes a sentence or two around figures it did
  not compute. If the catalogue can't answer, the agent says "I can't work that
  out yet". It never estimates.

## Consequences

- Dashboards read at most 30 days of small rollup documents, and year-long
  reports read monthly rollups. SC-005 holds without a warehouse, and one backup
  model covers everything.
- Figures are free per use and repeatable. Labels and forecasts can be
  explained line by line, and tested at T1 with fixed seeds.
- A new figure is a catalogue entry with a version. It is not a query in a
  controller.
- **Breaks if reversed.**
  - A controller that counts records itself, "just for this widget", lets the
    dashboard and its drill-down list disagree. That breaks FR-081. The
    figure-equals-list IT is the guard.
  - An agent that lets the model state a number, or run a query it wrote,
    breaks FR-088. Its answers stop matching the fixed reports, and a question
    can cross a location scope.
  - Scoring before excluding under-18s or opted-out members breaks FR-086 and
    FR-086a, even if their labels are hidden afterwards.
- Rollups must be kept in step with every event that changes a figure. A
  rebuild that doesn't equal the listener totals is a failing T2 test, not a
  tolerance.

## Alternatives considered

- **A shared analytics warehouse across tenants.** This puts cross-tenant data
  in one store, against ADR-0021 and ADR-0022. Rejected.
- **Mongo time-series collections for attendance.** Daily and hourly rollups
  are small enough as ordinary documents, and keep one backup model. Revisit if
  attendance volume outgrows them.
- **Machine-learned forecasts or risk scores.** Opaque, and they need more
  history than most gyms have. Rejected.
- **Model-written database queries for questions.** Unsafe, because they can
  read across locations, and not repeatable. Rejected in favour of a validated
  query plan.
