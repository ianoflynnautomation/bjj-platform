# Database contract: accessSettings

The owner's access policy (spec 010 slice S3, `#9261`, `#9262`). One document. When it is absent, check-in uses the defaults below. Money policy beyond this default waits for billing.

**Collection**: `accessSettings`
**Java**: `com.bjjeire.api.access.AccessSettings`
**Seeder**: none.
**API contract**: [../stc/gym/contract.yaml](../stc/gym/contract.yaml)
**Design record**: [../010-gym-management-insights/data-model.md](../010-gym-management-insights/data-model.md)

## Document

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | string | Always `access` |
| `countEntriesAsAttendance` | `countEntriesAsAttendance` | boolean | Default `false`. When true, an allowed entry that names no class also writes an attendance row |
| `pastDueRefuses` | `pastDueRefuses` | boolean | Default `true`. When false, a past-due membership is not refused for that reason |
| `pastDueRefuseAfterDays` | `pastDueRefuseAfterDays` | int | Default `7`. With `pastDueRefuses`, entry is refused when the location's local date is on or after `nextBillingOn` plus that many days. A missing `nextBillingOn` refuses immediately |
| `version` | `version` | long | Starts at 0 while the document is absent. The first save sets 1 |

An owner reads and replaces this document. A manager can read it. A stale `version` is refused and stores nothing.
