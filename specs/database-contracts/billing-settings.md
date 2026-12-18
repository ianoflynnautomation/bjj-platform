# Database contract: billingSettings

One location's billing rules (spec 010 slice S6, T108). A location with no document uses the defaults below.

**Collection**: `billingSettings`
**Java**: `com.bjjeire.api.billing.BillingSettings`
**Seeder**: none.
**API contract**: [../stc/gym/contract.yaml](../stc/gym/contract.yaml)

## Document

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | string | The location id |
| `pricesIncludeTax` | `pricesIncludeTax` | bool | Default `true` |
| `taxRates` | `taxRates` | object | Basis points per invoice line kind; a missing kind is untaxed. Default empty |
| `retryDays` | `retryDays` | int[] | Days after the due date a failed charge is tried again; rising, 1 to 30, at most ten. Default `[1, 3, 5, 7]` |
| `methods` | `methods` | string[] | What payers may save: `card`, `wallet`, `sepaDebit`, `bacsDebit`, `achDebit`. Default `[card, wallet]` |
| `version` | `version` | long | Starts at 0 |

## Indexes

None beyond `_id`.
