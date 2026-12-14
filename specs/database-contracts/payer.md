# Database contract: payers

The person who pays for one or more members (spec 010 slice S2). A member has one payer at a time.

**Collection**: `payers`
**Java**: `com.bjjeire.api.member.Payer`
**Seeder**: test dataset only, `seeder/data-test/payers/`.
**API contract**: [../stc/gym/contract.yaml](../stc/gym/contract.yaml)
**Design record**: [../010-gym-management-insights/data-model.md](../010-gym-management-insights/data-model.md)

## Document

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | string | 24-character hex |
| `memberId` | `memberId` | string \| absent | Set when the payer also trains |
| `name` | `name` | string | |
| `email` | `email` | string \| absent | |
| `memberIds` | `memberIds` | string[] | The members they pay for |
| `processorCustomerRefs` | `processorCustomerRefs` | object | Empty until billing stores a processor customer id |
| `version` | `version` | long | Starts at 0 |

## Indexes

None beyond `_id` in this slice. Card references arrive with billing.
