# Database contract: Location

One gym of the organisation (spec 007 slice 4). The Java type is `OrganisationLocation` so it does not clash with `common.Location`, the competition venue, which is already the OpenAPI schema `Location`.

**Collection**: `Location`
**Java**: `com.bjjeire.api.organisation.OrganisationLocation` (embedded `LocationAddress`)
**Seeder**: test dataset only, `seeder/data-test/locations/` (`_template.json` documents the shape). `acceptance-locations.json` holds two open locations: `bbbbbbbbbbbbbbbbbbbbbbbb` (`BJJ Éire`, Dublin, `Europe/Dublin`, EUR, country `IE`) and `cccccccccccccccccccccccc` (`New York Open`, `America/New_York`, USD, country `US`). The first id is also the id the start-up move assigns when it creates the bootstrap location. There is no production seed: the move creates the first location from `bjj-platform.bootstrap.location.*` when none exists.
**API contract**: [../stc/platform/contract.yaml](../stc/platform/contract.yaml)
**Design record**: [../007-tenant-ready-app/data-model.md](../007-tenant-ready-app/data-model.md)

## Document

No `createdAt` or `createdBy`. A location write is recorded in `AuditLog` with entity type `Location`.

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | ObjectId string | assigned on create. The bootstrap location is `bbbbbbbbbbbbbbbbbbbbbbbb` |
| `name` | `name` | string | 1–80, stored trimmed. Unique per organisation, ignoring case (`ux_location_name`) |
| `address` | `address` | `LocationAddress` | `street` (1–120), `postcode` (1–16), `city` (1–80), `region` (≤ 80, a blank stored as null), `country` |
| `address.country` | `address.country` | string | ISO 3166-1 alpha-2, required, stored upper case. A code that is not a country is 400 `Address.Country`. There is no street-level geocode: the country code is the check that the address is in its country |
| `coordinates` | `coordinates` | GeoJSON Point \| null | `[longitude, latitude]` when sent. Optional |
| `timeZone` | `timeZone` | string | a valid IANA `ZoneId`. Anything else is 400 `TimeZone` |
| `currency` | `currency` | string | ISO 4217 with two decimal places, stored upper case (amounts are hundredths, so JPY and KWD are refused, and so is MGA, which Stripe charges without decimals; a location stored before 2026-12-30 is not re-checked at start-up, and its next edit must choose a supported currency). Anything else is 400 `Currency`. EUR at launch for the BJJ Éire location |
| `state` | `state` | enum | `OPEN` \| `CLOSED`. A new location is `OPEN` |
| `stripeAccountId` | `stripeAccountId` | string \| null | the payee when the organisation pays per location, a connected Stripe account with charges enabled. Null in per-location mode: nothing is sold here (`#9123`). Returned only by the payments read |
| `stripeAccountRequestKey` | `stripeAccountRequestKey` | string \| null | the Stripe idempotency key for creating this payee's account: `connect-account-<slug>-<locationId>-<uuid>`, stored once before the first create, so a double click opens one account and no other organisation or environment on the same Stripe platform key can replay it. Unset when Stripe refuses the create, because Stripe replays a refusal for its key |
| `pendingStripeAccountId` | `pendingStripeAccountId` | string \| null | the location's account created at onboarding and not yet able to take charges; promoted as on `OrganisationSettings` |
| `closedAt` | `closedAt` | Instant \| null | set when the location is closed |
| `version` | `version` | long | 0 on create, +1 on each write. A missing version is 400 and a stale one is 409 |

Closing is refused with 409 `urn:bjjeire:location-in-use` while a competition at that location is not `CANCELLED` and not `FINISHED` and its day is today or later in the location's zone, or while a paid order there is `CONFIRMED` (paid and not yet sent). A location that is already closed is 409 `urn:bjjeire:conflict`. The version is checked first. Past competitions, sign-ups and orders stay. A new competition or product at a closed location is 409 `urn:bjjeire:location-closed`. Editing a closed location is allowed, and the edit does not reopen it. A competition or product that already names that location may keep it.

The same name again, differing only by case, is 409 `urn:bjjeire:conflict`. Saving a location under its own name with different capitalisation is allowed.

## Indexes

Declared in `config/MongoIndexInitializer`:

| Name | Keys | Notes |
|---|---|---|
| `ux_location_name` | `name` | unique, collation `en` strength secondary (case-insensitive) |
