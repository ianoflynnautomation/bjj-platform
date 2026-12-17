# Database contract: beltSystems

The ranks an organisation awards (spec 010 slice S4, `#9230`). Defined once for the organisation. Each location lists the systems it uses through `locationIds`.

**Collection**: `beltSystems`
**Java**: `com.bjjeire.api.belt.BeltSystem`
**Seeder**: test dataset only, `seeder/data-test/belt-systems/`.
**API contract**: [../stc/gym/contract.yaml](../stc/gym/contract.yaml)
**Design record**: [../010-gym-management-insights/data-model.md](../010-gym-management-insights/data-model.md)

## Document

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | string | 24-character hex |
| `name` | `name` | string | 1–80 characters |
| `kind` | `kind` | enum | `adult`, `kids`, `custom` |
| `seedKey` | `seedKey` | string \| absent | `adult` or `kids` on the two systems the API writes on first use. Absent on a custom system |
| `ranks` | `ranks` | array | 1–30 ranks, each `{key, name, colour, stripes, order}` |
| `ranks[].key` | `ranks.key` | string | Lower-case letters, digits and `-`. Unique in the system. Promotions and ranks store the key |
| `ranks[].name` | `ranks.name` | string | What people see |
| `ranks[].colour` | `ranks.colour` | string | `#RRGGBB` |
| `ranks[].stripes` | `ranks.stripes` | int | 0–4 |
| `ranks[].order` | `ranks.order` | int | Unique in the system. Lower comes first |
| `locationIds` | `locationIds` | string[] | Locations that use this system. May be empty |
| `createdAt` | `createdAt` | instant | |
| `version` | `version` | long | Optimistic concurrency. A stale version is 409 |

The first read of the systems writes **Adult** (white, blue, purple, brown, black; four stripes each, none on black) and **Kids** (white, then grey, yellow, orange and green, each with a white bar, a plain and a black bar; four stripes each), both used at every open location at that moment.

An edit changes future promotions only. A rank key a member holds cannot be removed (409 `urn:bjjeire:conflict`). Taking a location out of `locationIds` keeps every rank and promotion. They are hidden at that location until it uses the system again.

## Indexes

`ux_belt_systems_seed_key` unique and sparse on `seedKey`.
