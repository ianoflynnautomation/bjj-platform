# Database contract: memberships

One member on one plan (spec 010 slice S2, `#9210`). `soldAtLocationId` is the join location and decides where a hand payment belongs.

**Collection**: `memberships`
**Java**: `com.bjjeire.api.membership.Membership`
**Seeder**: none. Acceptance and the API create them.
**API contract**: [../stc/gym/contract.yaml](../stc/gym/contract.yaml)
**Design record**: [../010-gym-management-insights/data-model.md](../010-gym-management-insights/data-model.md)

## Document

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | string | 24-character hex |
| `memberId` | `memberId` | string | |
| `planId` | `planId` | string | |
| `soldAtLocationId` | `soldAtLocationId` | string | The join location |
| `startsOn` | `startsOn` | date | |
| `endsOn` | `endsOn` | date \| absent | While `trial`, the first day the trial is over (`startsOn` plus `trialDays`). Cleared when the membership becomes `active`. Also set when a notice is running, a fixed term ends, or the membership is cancelled |
| `state` | `state` | enum | See transitions |
| `classesLeft` | `classesLeft` | int \| absent | A class pack starts at the plan's class count |
| `nextBillingOn` | `nextBillingOn` | date \| absent | The next period for a recurring plan |
| `billingMode` | `billingMode` | enum | `manual` or `processor`, taken from Billing at the join location when the membership opens |
| `version` | `version` | long | Starts at 0 |

## States

`trial` → `active` ⇄ `frozen`, and `trial` → `cancelled` in one step with no notice. A read moves `trial` to `active` once `endsOn` has arrived, and clears `endsOn`. `active` → `pastDue` → `active` or `cancelled`. `active` → `cancelling` → `cancelled`. `active` → `cancelled` when the plan has no notice. `fixedTerm` and `classPack` may go `active` → `ended`. Any other transition is refused. A change of plan does not itself change the state. Each transition publishes `MembershipChanged` with the membership id only.

## Indexes

`ix_memberships_member` on `memberId`.

`ix_memberships_location_state_starts` on (`soldAtLocationId`, `state`, `startsOn`), for the dashboard's trials this week (spec 010 slice S5).
