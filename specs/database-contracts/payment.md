# Database contract: payments

A payment against a membership (spec 010 slice S2, `#9210`). Hand payments are written in this collection so a later billing slice can read them. `processor` is `none` until a processor confirms a charge.

**Collection**: `payments`
**Java**: `com.bjjeire.api.membership.GymPayment`
**Seeder**: none.
**API contract**: [../stc/gym/contract.yaml](../stc/gym/contract.yaml)
**Design record**: [../010-gym-management-insights/data-model.md](../010-gym-management-insights/data-model.md)

## Document

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | string | 24-character hex |
| `membershipId` | `membershipId` | string | |
| `memberId` | `memberId` | string | |
| `locationId` | `locationId` | string | The join location |
| `processor` | `processor` | enum | `none` for a hand payment. `stripe` is reserved for billing |
| `method` | `method` | enum \| absent | Absent while unpaid. Then `cash`, `bankTransfer` or `other`. A card is not a hand method |
| `amount` | `amount` | int | Minor units |
| `currency` | `currency` | string | ISO currency of the location |
| `status` | `status` | enum | `pending`, `succeeded`, `failed` |
| `at` | `at` | instant \| absent | When the hand payment was recorded |
| `recordedBy` | `recordedBy` | string \| absent | Staff login id. Manual only |
| `version` | `version` | long | Starts at 0 |

Opening a membership while Billing is off at the join location inserts one `pending` row. Recording a hand payment sets `method`, `amount`, `at`, `recordedBy` and `status` `succeeded`. Billing on at that location refuses the write and leaves no succeeded row.

## Indexes

`ix_payments_member_status` on `(memberId, status)`, for the unpaid list.

`ix_payments_location_status_at` on `(locationId, status, at)`, for the dashboard's revenue and failed payments (spec 010 slice S5).
