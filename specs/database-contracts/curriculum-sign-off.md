# Database contract: curriculumSignOffs

A coach confirming a member can do a curriculum technique (spec 010 slice S4, `#9231`).

**Collection**: `curriculumSignOffs`
**Java**: `com.bjjeire.api.belt.CurriculumSignOff`
**Seeder**: none.
**API contract**: [../stc/gym/contract.yaml](../stc/gym/contract.yaml)
**Design record**: [../010-gym-management-insights/data-model.md](../010-gym-management-insights/data-model.md)

## Document

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | string | 24-character hex |
| `memberId` | `memberId` | string | |
| `curriculumItemId` | `curriculumItemId` | string | |
| `byStaffId` | `byStaffId` | string | |
| `on` | `on` | date | |

Signing the same item off again for the same member returns the first sign-off and writes nothing.

## Indexes

`ux_curriculum_sign_offs_member_item` unique on (`memberId`, `curriculumItemId`).
