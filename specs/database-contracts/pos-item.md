# Database contract: posItems and posReaders

What the front desk sells that is not a plan or a merch product, such as drinks, and the card readers paired to each location (spec 010 slice S9, `#9250`).

**Collections**: `posItems`, `posReaders`
**Java**: `com.bjjeire.api.pos.PosItem`, `com.bjjeire.api.pos.PosReader`
**Seeder**: none.
**API contract**: [../stc/gym/contract.yaml](../stc/gym/contract.yaml)

## `posItems`

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | ObjectId string | |
| `locationId` | `locationId` | ObjectId string | |
| `name` | `name` | string | 1–80 |
| `price` | `price` | int | Minor units in the location's currency, 0–1,000,000 |
| `taxRate` | `taxRate` | int | Basis points, 0–10,000 |
| `active` | `active` | boolean | An inactive item is kept and not offered |
| `version` | `version` | long | Starts at 0 |

Index `ix_pos_item_location` on (`locationId`, `name`).

## `posReaders`

A reader is registered in the organisation's own payment-provider account (ADR-0025: standard connected accounts have their own dashboard). Pairing stores its id here once the processor confirms it exists on that account.

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | ObjectId string | |
| `locationId` | `locationId` | ObjectId string | |
| `label` | `label` | string | 1–60 |
| `processorRef` | `processorRef` | string | The processor's reader id (`tmr_…`) |
| `deviceType` | `deviceType` | string? | As the processor names it |
| `pairedAt` | `pairedAt` | instant | |
| `pairedBy` | `pairedBy` | string? | Staff login |

Index `ux_pos_reader_ref` on `processorRef`, **unique**: a reader is paired to one location.
