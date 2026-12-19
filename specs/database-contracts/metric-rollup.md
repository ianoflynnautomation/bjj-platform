# Database contract: metricRollups

One metric's value at one location on one day, or once compacted, in one month (spec 010 slices S5 and S10, ADR-0034). The value is written by recounting the metric's own rule from the records, never by adding to it. A listener that runs twice, and the nightly rebuild, leave the same value.

**Collection**: `metricRollups`
**Java**: `com.bjjeire.api.metrics.MetricRollup`
**Seeder**: none. The nightly sweep and the listeners write it.
**API contract**: [../stc/insights/contract.yaml](../stc/insights/contract.yaml)
**Design record**: [../010-gym-management-insights/data-model.md](../010-gym-management-insights/data-model.md)

## Document

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | string | 24-character hex |
| `locationId` | `locationId` | string | |
| `grain` | `grain` | enum \| absent | Absent for a daily rollup; `month` once compacted (slice S10) |
| `day` | `day` | date | The local day at the location; for a monthly rollup, the month's first day |
| `metric` | `metric` | string | A catalogue key from `com.bjjeire.api.metrics.Metric`. `checkIns` (slice S5) and `checkInsByHour` (slice S10) |
| `dimensions` | `dimensions` | object | `{}` for the location's total. `checkInsByHour` has `hour` (`0`–`23`, local time of the check-in) and `weekday` (`1` Monday to `7` Sunday, of the session day), both strings. Later slices may add `plan`, `item`, `method`, `classId` and `coachId` |
| `value` | `value` | long | The count the metric's rule gives for that location and day |
| `version` | `version` | int | The metric's rule version that produced the value |
| `updatedAt` | `updatedAt` | instant | When it was last recounted |

## Writers

- `AttendanceRecorded`: recounts `checkIns` and `checkInsByHour` at the attendance's location on its `sessionDate`. A recount of `checkInsByHour` deletes that day's hour rows that no longer have a check-in. A recount for a day whose month already has `grain` `month` rows recounts that month instead and writes no daily row.
- `MetricRollupSweep`, nightly at 03:30 UTC, one copy at a time (ShedLock `metricRollupSweep`): recounts today and the two days before it, at every open location where the metric's feature is on. It then compacts (slice S10): every full month whose last day is more than 90 days before the location's today is recounted from the records into `grain` `month` rows, with the same dimensions, and that month's daily rows are deleted. A second run finds no daily rows and changes nothing. Before compacting, it builds `checkInsByHour` for every attendance day earlier than the location's earliest hour rollup (history from before slice S10); a second run finds no such day.

## Indexes

`ux_metric_rollups_grain_key` unique on (`locationId`, `grain`, `day`, `metric`, `dimensions`). It replaces `ux_metric_rollups_key` (slice S5), which the API drops at startup: that key had no `grain`, so a month's rollup would clash with its first day's.

## Indexes the metric catalogue reads (other collections)

`ix_members_location_state_created` on `members` (`homeLocationId`, `state`, `createdAt`).

`ix_memberships_location_state_starts` on `memberships` (`soldAtLocationId`, `state`, `startsOn`).

`ix_payments_location_status_at` on `payments` (`locationId`, `status`, `at`).

`ix_memberships_location_cancelled` on `memberships` (`soldAtLocationId`, `cancelledOn`), for the cancellations figure (slice S10).

`ix_attendance_location_date` on `attendance` (`locationId`, `sessionDate`), declared with attendance, for check-ins and their hourly recount.
