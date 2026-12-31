# Database contract: invoices

What a payer owes for one billing period at one location, with a line per membership (spec 010 slice S6, `#9211`–`#9215`, ADR-0033).

**Collection**: `invoices`
**Java**: `com.bjjeire.api.billing.Invoice`
**Seeder**: none.
**API contract**: [../stc/gym/contract.yaml](../stc/gym/contract.yaml)
**Design record**: [../010-gym-management-insights/data-model.md](../010-gym-management-insights/data-model.md)

## Document

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | string | 24-character hex |
| `runKey` | `runKey` | string | `payerId\|locationId\|periodStart\|membershipIds` (sorted). Unique, so a second billing run raises nothing. A desk sale's invoice (spec 010 slice S9) is `sale\|<saleId>` |
| `payerId` | `payerId` | string \| null | Null only on a desk sale to a walk-in |
| `locationId` | `locationId` | string | |
| `membershipIds` | `membershipIds` | string[] | |
| `lines` | `lines` | object[] | `{kind, refId, memberId, description, amount, taxRate, taxAmount}`. `kind` is `membership`, `signUpFee`, `privateLesson`, `lateFee` or `sale`. `amount` is after discounts, minor units. `taxRate` is basis points |
| `discounts` | `discounts` | object[] | `{discountId, name, memberId, refId, amount}`: each discount as taken, with its name copied |
| `taxTotal` | `taxTotal` | int | Minor units |
| `total` | `total` | int | Minor units; tax is inside it when the location's prices include tax |
| `refunded` | `refunded` | int | Minor units refunded so far |
| `currency` | `currency` | string | |
| `periodStart` | `periodStart` | date | |
| `issuedAt` | `issuedAt` | instant | |
| `dueOn` | `dueOn` | date | The period's start |
| `status` | `status` | enum | `draft`, `open`, `paid`, `pastDue`, `void`, `refunded`, `partiallyRefunded`. A desk sale's invoice stays `draft` until the desk takes the money (then `paid`) or the sale is cancelled (`void`); the billing run, pay-now and the receipt mail never touch it |
| `attempts` | `attempts` | object[] | `{at, paymentId, outcome, failureCode}`; `outcome` is `pending`, `failed` or `actionRequired`. A paid invoice keeps its last attempt `pending` here; the API serves it as `succeeded` |
| `nextAttemptOn` | `nextAttemptOn` | date \| absent | When the run charges it next. Absent while a payment is pending (including one on the hosted page), once paid or past due, and while the payer has no saved payment method: such an invoice waits, with no attempt, until one is saved. The run claims an invoice by unsetting it |
| `version` | `version` | long | Starts at 0 |

A zero total is `paid` as raised. A failed charge sets `nextAttemptOn` to the next retry day; after the last, `status` is `pastDue`. A succeeded payment sets `paid`. A refund adds to `refunded` and sets `partiallyRefunded`, or `refunded` once it covers the total.

## Indexes

`ux_invoices_run_key` unique on `runKey`.

`ix_invoices_location_status_next_attempt` on `(locationId, status, nextAttemptOn)`, for the billing run.

`ix_invoices_status_due` on `(status, dueOn)`.

`ix_invoices_payer_issued` on `(payerId, issuedAt)`, for `/me/billing`.

`ix_invoices_line_member` on `lines.memberId` and `ix_invoices_memberships` on `membershipIds`, for a member's history and discount periods.
