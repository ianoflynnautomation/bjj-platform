# Database contract: rankRequirements

What one step in a belt system needs (spec 010 slice S4, `#9231`). A step is the next stripe on the same belt, or the next belt with no stripes. Every field is optional: an unset field asks for nothing.

**Collection**: `rankRequirements`
**Java**: `com.bjjeire.api.belt.RankRequirement`
**Seeder**: test dataset only, `seeder/data-test/rank-requirements/`.
**API contract**: [../stc/gym/contract.yaml](../stc/gym/contract.yaml)
**Design record**: [../010-gym-management-insights/data-model.md](../010-gym-management-insights/data-model.md)

## Document

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | string | 24-character hex |
| `beltSystemId` | `beltSystemId` | string | |
| `step` | `step` | object | `{fromRank, fromStripe, toRank, toStripe}`. The API works out `from` from the system's order |
| `step.fromRank` | `step.fromRank` | string \| absent | Absent for the system's first rank with no stripes |
| `step.fromStripe` | `step.fromStripe` | int \| absent | |
| `step.toRank` | `step.toRank` | string | A rank key of the system |
| `step.toStripe` | `step.toStripe` | int | 0 to that rank's stripes |
| `minClasses` | `minClasses` | int \| absent | Classes attended at any of the organisation's locations since the last promotion, not counting that day |
| `minWeeksAtRank` | `minWeeksAtRank` | int \| absent | Whole weeks since the last promotion |
| `minAge` | `minAge` | int \| absent | Whole years on the day the list is read. A member with no date of birth does not meet it |
| `curriculumItemIds` | `curriculumItemIds` | string[] | Items a coach must have signed off. Empty asks for none |
| `version` | `version` | long | |

Saving a requirement for a step that has one replaces it.

## Indexes

`ux_rank_requirements_step` unique on (`beltSystemId`, `step.toRank`, `step.toStripe`).
