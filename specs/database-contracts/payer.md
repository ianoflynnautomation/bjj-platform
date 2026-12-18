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
| `athleteId` | `athleteId` | string \| absent | The platform sign-in of a payer who joined online signed in (ADR-0023). A parent who does not train is found by it for `/me/family` and `/me/billing` (slice S6) |
| `processorCustomerRefs` | `processorCustomerRefs` | object | Processor customer id per `stripe:<connected account>`, written the first time billing charges at that account (slice S6) |
| `defaultPaymentMethodRef` | `defaultPaymentMethodRef` | string \| absent | The processor's saved method id (`pm_…`), set from the processor's event. Never a card number |
| `defaultPaymentMethod` | `defaultPaymentMethod` | enum \| absent | Its kind: `card`, `wallet`, `sepaDebit`, `bacsDebit`, `achDebit` |
| `version` | `version` | long | Starts at 0 |

## Indexes

`ix_payers_athlete` sparse on `athleteId` (slice S6).
