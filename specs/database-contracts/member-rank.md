# Database contract: memberRanks

The rank a member holds in one belt system, across every location of the organisation (spec 010 slice S4, FR-035, `#9235`). It moves only when a promotion is recorded.

**Collection**: `memberRanks`
**Java**: `com.bjjeire.api.belt.MemberRank`
**Seeder**: test dataset only, `seeder/data-test/member-ranks/`.
**API contract**: [../stc/gym/contract.yaml](../stc/gym/contract.yaml)
**Design record**: [../010-gym-management-insights/data-model.md](../010-gym-management-insights/data-model.md)

## Document

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | string | 24-character hex |
| `memberId` | `memberId` | string | |
| `beltSystemId` | `beltSystemId` | string | |
| `rank` | `rank` | string | A rank key of the system, as it was when awarded |
| `stripes` | `stripes` | int | |
| `since` | `since` | date | The date of the last promotion, or the imported date. Time at rank and classes count from it |
| `promotionId` | `promotionId` | string | The promotion that set this rank. A second write for the same step matches on it and loses |
| `readiness` | `readiness` | object \| absent | `{ready, met[], missing[], computedAt}`: the last result of the readiness rules. Refreshed when attendance, a sign-off or a promotion is recorded and when the readiness list is read. It is a cache: the list recomputes it |

## Indexes

`ux_member_ranks_member_system` unique on (`memberId`, `beltSystemId`).

`ix_member_ranks_system` on `beltSystemId`.
