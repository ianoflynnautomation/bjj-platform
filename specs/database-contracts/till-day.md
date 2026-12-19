# Database contract: tillDays

One location's front-desk day (spec 010 slice S9, `#9253`). The first sale of the location's calendar day opens it; a manager closes it with the cash counted.

**Collection**: `tillDays`
**Java**: `com.bjjeire.api.pos.TillDay`
**Seeder**: none.
**API contract**: [../stc/gym/contract.yaml](../stc/gym/contract.yaml)

## Document

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | ObjectId string | |
| `locationId` | `locationId` | ObjectId string | |
| `day` | `day` | date | The location's calendar day |
| `state` | `state` | string | `open`, `closed` |
| `openedBy` | `openedBy` | string? | Staff login of the first sale |
| `openedAt` | `openedAt` | instant | |
| `closedBy` | `closedBy` | string? | |
| `closedAt` | `closedAt` | instant? | |
| `openingFloat` | `openingFloat` | int | Cash in the drawer before the first sale, given at close. Minor units |
| `cardTotal` | `cardTotal` | int | Reader payments that went through, at close |
| `cashTotal` | `cashTotal` | int | Cash taken, at close |
| `refunds` | `refunds` | int | Refunds of the day's sales, card and cash, at close |
| `cashRefunds` | `cashRefunds` | int | The cash part of `refunds` |
| `expectedCash` | `expectedCash` | int | `openingFloat + cashTotal − cashRefunds` |
| `cashCounted` | `cashCounted` | int? | |
| `difference` | `difference` | int? | `cashCounted − expectedCash`; negative is short |
| `version` | `version` | long | Starts at 0. Every sale moves it twice (when it opens the day and once it is stored), so a close sent with a version read before a sale started is refused |

## Indexes

| Name | Keys | Notes |
|---|---|---|
| `ux_till_day_location_day` | `locationId`, `day` | **unique**: one till day per location and day, however many sales open it at once |
