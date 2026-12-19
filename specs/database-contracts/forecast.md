# Database contract: forecasts

A revenue forecast as it was made (spec 010 slice S11, ADR-0034): one a day for each set of locations, replaced when it is read again that day. Kept so the forecast can be checked against the revenue that came in (SC-006), and so the slice S13 agent can say why it moved (`#9313`). What-ifs are never kept.

**Collection**: `forecasts`
**Java**: `com.bjjeire.api.forecast.Forecast`
**Seeder**: none. `GET /api/v1/forecast/admin` writes it.
**API contract**: [../stc/insights/contract.yaml](../stc/insights/contract.yaml)
**Design record**: [../010-gym-management-insights/data-model.md](../010-gym-management-insights/data-model.md)

## Document

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | string | 24-character hex |
| `madeOn` | `madeOn` | date | The first location's local day when it was made |
| `locationKey` | `locationKey` | string | The sorted `locationIds` joined with commas |
| `locationIds` | `locationIds` | string[] | The locations in the totals: in scope, Billing on, with history |
| `throughMonth` | `throughMonth` | string | The last month forecast, `yyyy-MM` |
| `historyMonths` | `historyMonths` | int | Full months of billing history before `madeOn`'s month |
| `uncertain` | `uncertain` | bool | Fewer than three history months: renewals only |
| `basis` | `basis` | object | `memberships`, `frozen`, `churnRate` (basis points a month), `joinersPerMonth`, `windowMonths` |
| `totals` | `totals` | object[] | One per currency: `currency`, `joinerValue`, `packsPerMonth`, `months` [{`month`, `expected`, `low`, `high`, `nextYear`}], amounts in minor units |
| `madeAt` | `madeAt` | instant | When it was last made that day |

## Writers

- `GET /api/v1/forecast/admin` replaces the document for (`madeOn`, `locationKey`), inserting it the first time that day. `POST` (a what-if) writes nothing.

## Indexes

- `ux_forecasts_made_on_locations`: unique on (`madeOn`, `locationKey`).
