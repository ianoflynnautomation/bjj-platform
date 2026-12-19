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
| `cancelledOn` | `cancelledOn` | date \| absent | The local day staff or the member cancelled a membership that was past its trial (to `cancelling` or `cancelled`). Kept when `cancelling` becomes `cancelled`. Not set for a trial cancelled. The reports' cancellations and churn read it (slice S10). Memberships cancelled before S10 are dated once at startup (`CancelledOnBackfill`): under notice by `endsOn` less the plan's notice, otherwise by the day of the last audited change, else `endsOn`; a trial cancelled during its trial stays absent |
| `state` | `state` | enum | See transitions |
| `classesLeft` | `classesLeft` | int \| absent | A class pack starts at the plan's class count |
| `nextBillingOn` | `nextBillingOn` | date \| absent | The next period for a recurring plan. With Billing on, the first is `startsOn` (or the day the trial ends), and the billing run moves it on one period when it raises the invoice. Absent on a free plan |
| `discountIds` | `discountIds` | string[] | Discounts this membership takes each period (slice S6, `#9213`). Empty by default |
| `pastDueSince` | `pastDueSince` | date \| absent | The due date of the invoice whose retries ran out (slice S6, `#9214`). The access policy's grace days count from it. Cleared when a payment succeeds |
| `billingMode` | `billingMode` | enum | `manual` or `processor`, taken from Billing at the join location when the membership opens |
| `version` | `version` | long | Starts at 0 |

## States

`trial` → `active` ⇄ `frozen`, and `trial` → `cancelled` in one step with no notice. A read moves `trial` to `active` once `endsOn` has arrived, and clears `endsOn`. `active` → `pastDue` → `active` or `cancelled`. `active` → `cancelling` → `cancelled`. `active` → `cancelled` when the plan has no notice. `fixedTerm` and `classPack` may go `active` → `ended`. Any other transition is refused. A change of plan does not itself change the state. Each transition publishes `MembershipChanged` with the membership id only.

## Indexes

`ix_memberships_member` on `memberId`.

`ix_memberships_location_state_starts` on (`soldAtLocationId`, `state`, `startsOn`), for the dashboard's trials this week (spec 010 slice S5).

`ix_memberships_location_cancelled` on (`soldAtLocationId`, `cancelledOn`), for the reports' cancellations (spec 010 slice S10).
