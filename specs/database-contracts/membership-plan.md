# Database contract: membershipPlans

A plan a member can join (spec 010 slice S2, `#9210`). The price is stored per location. Access windows are evaluated at check-in, in the location's time zone (spec 010 slice S3, `#9260`, `#9261`).

**Collection**: `membershipPlans`
**Java**: `com.bjjeire.api.membership.MembershipPlan`
**Seeder**: test dataset only, `seeder/data-test/membership-plans/`.
**API contract**: [../stc/gym/contract.yaml](../stc/gym/contract.yaml)
**Design record**: [../010-gym-management-insights/data-model.md](../010-gym-management-insights/data-model.md)

## Document

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | string | 24-character hex |
| `name` | `name` | string | |
| `kind` | `kind` | enum | `recurring`, `fixedTerm`, `classPack`, `dropIn`, `free` |
| `locationIds` | `locationIds` | string[] | Locations that sell the plan |
| `prices` | `prices` | object[] | `{locationId, amount, currency}` minor units. Currency matches the location |
| `period` | `period` | enum \| absent | `week`, `month`, `year` for a recurring or fixed term |
| `termPeriods` | `termPeriods` | int \| absent | Fixed term length |
| `classCount` | `classCount` | int \| absent | Class pack size |
| `signUpFee` | `signUpFee` | int \| absent | Minor units |
| `trialDays` | `trialDays` | int | 0 when there is no trial |
| `accessWindows` | `accessWindows` | object[] | `{locationId, weekday, from, to}`. Weekday is ISO: 1 Monday through 7 Sunday. `from` is included and `to` is excluded. No overnight window |
| `anyOpenHours` | `anyOpenHours` | boolean | True means any hour at the plan's locations. Empty windows with this false also mean no hour restriction |
| `cancellation` | `cancellation` | object | `{noticeDays}` |
| `freeze` | `freeze` | object | `{allowed, maxWeeks}` |
| `active` | `active` | boolean | An inactive plan is not offered |
| `version` | `version` | long | Starts at 0 |

`kind` is `recurring`, `fixedTerm`, `classPack`, `dropIn` or `free`.

## Indexes

Plans are read by name. No extra index in this slice.
