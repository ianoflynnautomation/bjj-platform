# Database contract: discounts

A discount an owner or manager creates and a member takes at joining (by code) or staff apply to a membership (spec 010 slice S6, `#9213`).

**Collection**: `discounts`
**Java**: `com.bjjeire.api.billing.Discount`
**Seeder**: none.
**API contract**: [../stc/gym/contract.yaml](../stc/gym/contract.yaml)

## Document

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | string | 24-character hex |
| `name` | `name` | string | At most 80 characters; copied onto each invoice it is taken on |
| `code` | `code` | string \| absent | Upper case. Unique when present |
| `kind` | `kind` | enum | `percent` (value in basis points) or `amount` (value in minor units) |
| `value` | `value` | int | Above 0; a percentage at most 10000 |
| `periods` | `periods` | int \| absent | How many billing periods it lasts per membership; absent for good |
| `planIds` | `planIds` | string[] | Empty for every plan |
| `active` | `active` | bool | |
| `version` | `version` | long | Starts at 0 |

A membership names the discounts it takes in `memberships.discountIds`. The periods used are counted from the invoices that carry the discount for that membership.

## Indexes

`ux_discounts_code` unique, sparse, on `code`.
