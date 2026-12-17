# Database contract: promotions

One stripe or belt a person awarded (spec 010 slice S4, `#9232`, `#9234`). Immutable. A correction is a new promotion that names the one it supersedes. Nothing in the platform writes one without a staff caller (umbrella FR-081).

**Collection**: `promotions`
**Java**: `com.bjjeire.api.belt.Promotion`
**Seeder**: test dataset only, `seeder/data-test/promotions/`.
**API contract**: [../stc/gym/contract.yaml](../stc/gym/contract.yaml)
**Design record**: [../010-gym-management-insights/data-model.md](../010-gym-management-insights/data-model.md)

## Document

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | string | 24-character hex |
| `memberId` | `memberId` | string | |
| `beltSystemId` | `beltSystemId` | string | |
| `fromRank` | `fromRank` | string \| absent | Absent for a member's first rank in the system |
| `fromStripes` | `fromStripes` | int \| absent | |
| `toRank` | `toRank` | string | |
| `toStripes` | `toStripes` | int | |
| `on` | `on` | date | The day it was awarded. An import keeps the date it was given |
| `byStaffId` | `byStaffId` | string | The staff login that recorded it, or under support access the token subject |
| `locationId` | `locationId` | string \| absent | Where it was recorded. Absent on an import |
| `supersedes` | `supersedes` | string \| absent | The promotion this one corrects |
| `source` | `source` | enum | `coach`, `import` |
| `recordedAt` | `recordedAt` | instant | |

A member's history is every promotion that no later one supersedes, newest first.

## Indexes

`ix_promotions_member_system` on (`memberId`, `beltSystemId`, `on`).

`ux_promotions_supersedes` unique and sparse on `supersedes`: a promotion is corrected once.
