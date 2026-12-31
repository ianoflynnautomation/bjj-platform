# Database contract: accessEvents

One attempt to enter (spec 010 slice S3, `#9260`, `#9261`, `#9262`). Written while Facility access is on at the location, and kept when that switch is turned off.

**Collection**: `accessEvents`
**Java**: `com.bjjeire.api.access.AccessEvent`
**Seeder**: none. The API writes every attempt.
**API contract**: [../stc/gym/contract.yaml](../stc/gym/contract.yaml)
**Design record**: [../010-gym-management-insights/data-model.md](../010-gym-management-insights/data-model.md)

## Document

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | string | 24-character hex |
| `memberId` | `memberId` | string \| absent | Absent when the code matches no member |
| `checkInPointId` | `checkInPointId` | string \| absent | The tablet, when the attempt came from one |
| `locationId` | `locationId` | string | |
| `sessionId` | `sessionId` | string \| absent | The class occurrence, when the attempt named one |
| `at` | `at` | instant | |
| `outcome` | `outcome` | enum | `allowed`, `refused`, `overridden` |
| `reason` | `reason` | enum \| absent | `notCovered`, `outsideHours`, `pastDue`, `frozen`, `cancelled`, `unknownCode`. Absent when the member was allowed. An override keeps the original refusal here |
| `opId` | `opId` | string | Unique. A staff override uses the original id with `:override` appended |

`outcome` is `allowed`, `refused` or `overridden`.

`reason` is `notCovered`, `outsideHours`, `pastDue`, `frozen`, `cancelled` or `unknownCode`.

## Indexes

`ux_access_events_op` unique on `opId`.

`ix_access_events_location_at` on (`locationId`, `at` descending).

`ix_access_events_at` on `at` descending, for an owner's refusals of the last day across every location.
