# Database contract: refunds

Money given back against one payment (spec 010 slice S6, `#9215`).

**Collection**: `refunds`
**Java**: `com.bjjeire.api.billing.Refund`
**Seeder**: none.
**API contract**: [../stc/gym/contract.yaml](../stc/gym/contract.yaml)

## Document

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | string | 24-character hex. Sent to the processor as metadata, so its event finds the row |
| `paymentId` | `paymentId` | string | |
| `invoiceId` | `invoiceId` | string \| absent | |
| `locationId` | `locationId` | string | |
| `amount` | `amount` | int | Minor units; never more than is left of the payment |
| `currency` | `currency` | string | |
| `reason` | `reason` | string \| absent | At most 200 characters |
| `byStaffId` | `byStaffId` | string | The staff login that refunded |
| `processorRef` | `processorRef` | string \| absent | The processor's refund id (`re_…`) |
| `status` | `status` | enum | `pending`, `succeeded`, `failed`. A hand payment's refund is `succeeded` at once. A processor's stays `pending` until its refund event, read again by id, says `succeeded`; a refusal the processor answers at once is `failed` |
| `at` | `at` | instant | |
| `version` | `version` | long | Starts at 0 |

## Indexes

`ix_refunds_payment` on `paymentId`.
