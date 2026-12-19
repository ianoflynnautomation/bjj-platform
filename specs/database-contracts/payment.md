# Database contract: payments

One payment: by hand while Billing is off (spec 010 slice S2, `#9210`), or one charge of an invoice by the processor while Billing is on (slice S6, `#9211`–`#9215`). Billing's history reads both kinds.

**Collection**: `payments`
**Java**: `com.bjjeire.api.billing.Payment` (was `membership.GymPayment` until slice S6; the collection and its fields did not change name)
**Seeder**: none.
**API contract**: [../stc/gym/contract.yaml](../stc/gym/contract.yaml)
**Design record**: [../010-gym-management-insights/data-model.md](../010-gym-management-insights/data-model.md)

## Document

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | string | 24-character hex |
| `membershipId` | `membershipId` | string \| absent | A hand payment's membership. Absent on a processor charge, which belongs to an invoice |
| `memberId` | `memberId` | string \| absent | A hand payment's member; on a processor charge, the member on the invoice's first line |
| `invoiceId` | `invoiceId` | string \| absent | The invoice a processor charge is for; also on desk cash, which pays a desk sale's invoice (spec 010 slice S9) |
| `payerId` | `payerId` | string \| absent | Who was charged |
| `locationId` | `locationId` | string | The join location |
| `processor` | `processor` | enum | `none` for a hand payment or desk cash, `stripe` for a charge or a card on a desk reader |
| `method` | `method` | enum \| absent | Absent while a hand payment is unpaid. Hand: `cash`, `bankTransfer`, `other`. Processor: `card`, `wallet`, `sepaDebit`, `bacsDebit`, `achDebit`. Desk: `cash` (processor `none`, succeeded at once) or `terminal` (a card on a paired reader, pending until the processor's event is read back) |
| `amount` | `amount` | int | Minor units |
| `refunded` | `refunded` | int | Minor units reserved by refunds that are pending or succeeded, raised in one conditional write so it never passes `amount`; a failed refund gives its share back. 0 on a payment never refunded (absent on rows written before slice S6) |
| `currency` | `currency` | string | ISO currency of the location |
| `applicationFee` | `applicationFee` | int | The platform's fee on a charge, minor units (ADR-0025). 0 on a hand payment |
| `processorRef` | `processorRef` | string \| absent | The processor's payment id (`pi_…`) |
| `processorAccount` | `processorAccount` | string \| absent | The connected account charged; a refund goes back to it |
| `failureCode` | `failureCode` | string \| absent | The processor's decline code |
| `status` | `status` | enum | `pending`, `succeeded`, `failed`. Moves out of `pending` once |
| `at` | `at` | instant \| absent | When it was recorded or charged |
| `recordedBy` | `recordedBy` | string \| absent | Staff login id. Hand payments only |
| `version` | `version` | long | Starts at 0 |

Opening a membership while Billing is off at the join location inserts one `pending` hand row. Recording a hand payment sets `method`, `amount`, `at`, `recordedBy` and `status` `succeeded`. Billing on at that location refuses the write.

A processor charge, or a payment the payer starts on the processor's hosted page, is inserted `pending` before the processor is asked. While one is pending, the billing run does not charge that invoice again. It becomes `succeeded` or `failed` only when the processor's event, read again by id, says so; a decline the processor answers at once marks it `failed` straight away.

## Indexes

`ix_payments_member_status` on `(memberId, status)`, for the unpaid list.

`ix_payments_location_status_at` on `(locationId, status, at)`, for the dashboard's revenue and failed payments (spec 010 slice S5).

`ix_payments_invoice` on `invoiceId` and `ix_payments_payer` on `payerId`, for the billing history.
