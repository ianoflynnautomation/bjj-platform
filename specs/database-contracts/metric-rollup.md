# Database contract: metricRollups

One metric's value at one location on one day (spec 010 slice S5, ADR-0034). The value is written by recounting the metric's own rule from the records, never by adding to it. A listener that runs twice, and the nightly rebuild, leave the same value.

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
| `day` | `day` | date | The local day at the location |
| `metric` | `metric` | string | A catalogue key from `com.bjjeire.api.metrics.Metric`. Slice S5 writes `checkIns` |
| `dimensions` | `dimensions` | object | `{}` for the location's total. Later slices add `plan`, `item`, `method`, `classId`, `coachId` and `hour` |
| `value` | `value` | long | The count the metric's rule gives for that location and day |
| `version` | `version` | int | The metric's rule version that produced the value |
| `updatedAt` | `updatedAt` | instant | When it was last recounted |

## Writers

- `AttendanceRecorded`: recounts `checkIns` at the attendance's location on its `sessionDate`.
- `MetricRollupSweep`, nightly at 03:30 UTC, one copy at a time (ShedLock `metricRollupSweep`): recounts today and the two days before it, at every open location where the metric's feature is on.

Daily rollups older than 90 days are compacted into monthly ones from slice S10 (ADR-0034). Nothing deletes a rollup in S5.

## Indexes

`ux_metric_rollups_key` unique on (`locationId`, `day`, `metric`, `dimensions`).

## Indexes the metric catalogue reads (other collections)

`ix_members_location_state_created` on `members` (`homeLocationId`, `state`, `createdAt`).

`ix_memberships_location_state_starts` on `memberships` (`soldAtLocationId`, `state`, `startsOn`).

`ix_payments_location_status_at` on `payments` (`locationId`, `status`, `at`).
