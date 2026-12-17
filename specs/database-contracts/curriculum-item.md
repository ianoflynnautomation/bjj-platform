# Database contract: curriculumItems

A technique a requirement can ask a coach to sign off (spec 010 slice S4, `#9231`).

**Collection**: `curriculumItems`
**Java**: `com.bjjeire.api.belt.CurriculumItem`
**Seeder**: none.
**API contract**: [../stc/gym/contract.yaml](../stc/gym/contract.yaml)
**Design record**: [../010-gym-management-insights/data-model.md](../010-gym-management-insights/data-model.md)

## Document

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | string | 24-character hex |
| `beltSystemId` | `beltSystemId` | string | |
| `name` | `name` | string | 1–120 characters |
| `link` | `link` | string \| absent | An `https` link to an external video |

## Indexes

`ix_curriculum_items_system` on `beltSystemId`.
