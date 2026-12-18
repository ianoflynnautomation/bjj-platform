# Feature: Insights

**Status**: Living for the dashboard (spec 010 slice S5, `#9280`–`#9283`). Reporting, attendance analytics, revenue forecasting, member insights and the agents are not built. Design record: [specs/010-gym-management-insights/](../010-gym-management-insights/spec.md). Decision: [ADR-0034](../../docs/adr/0034-insights-fixed-rules-over-rollups.md) (proposed).
**Database**: `metricRollups` ([metric-rollup.md](../database-contracts/metric-rollup.md)). The dashboard reads `members`, `memberships`, `classSessions`, `attendance` and `payments` ([gym.md](gym.md)).
**API**: `GET /api/v1/dashboard/admin`, `GET /api/v1/dashboard/admin/figure/{key}`. Served surface: [specs/stc/insights/contract.yaml](../stc/insights/contract.yaml).
**SPA routes**: `/admin/dashboard`, shown while `Dashboard` is on to every staff role. While `Dashboard` is off, `/admin/dashboard` leads to the sales dashboard at `/admin/shop/dashboard` when `Merch` is on ([admin.md](admin.md)), which a coach or the front desk may not open, as before slice S5; otherwise it lands on the default page, as an absent tab does (`#8005`).
**Feature flags**: `Dashboard` gates the routes: off is 404 ahead of authentication. `Dashboard` is switched for the whole organisation. Each figure also follows the feature that owns its records, at each location: `Gym` (members, trials, classes), `Attendance` (check-ins), `Booking` (places booked), `Billing` (revenue, failed payments).
**Acceptance**: `bjjeire-tests/specs/features/insights.md` (`#9280`–`#9283` planned)
**Requirements**: `bjjeire/requirements` · platform epic (`#9280`–`#9283` for this slice; provisional ids). Overlay: [specs/stc/insights/](../stc/insights/spec.md)

An owner, a manager, a coach or the front desk opens one screen that says where the gym stands today, at the locations they work at. Each figure leads to the records behind it.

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

## Edge cases

- An organisation of 20,000 members and 200 locations gets its dashboard in under 3 seconds (SC-005).
- A location in another time zone is read on its own day.
- A trial that has turned into a membership is no longer counted as a trial.
- A session with no capacity shows "No limit".

## Out of scope

- Members drifting (slice S12), reports and exports (slice S10), forecasts (slice S11) and the agents (slice S13).
- Choosing one location on the screen. The API takes `locationId`; the screen shows every location the caller works at.
- Paging the lists behind the figures. A list returns every record the figure counts.
