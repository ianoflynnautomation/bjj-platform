---
feature: platform
ssot: specs/features/platform.md
database: OrganisationSettings and Location (specs/database-contracts/organisation-settings.md, location.md); academy keys on BjjEireCompetitionRegistration; specs/database-contracts/bjjeire-competition-registration.md, account.md
api_package: com.bjjeire.api.organisation, com.bjjeire.api.web (FeatureFlag), com.bjjeire.api.competition (AcademyNames, academy suggestions), com.bjjeire.api.account and com.bjjeire.api.registration (academy input), com.bjjeire.api.config (SecurityConfig, ReadOnlyModeFilter, MongoIndexInitializer)
spa: src/bjjeire-app/src/pages/DirectoryClosedPage.tsx, config/paths.ts (legacyRedirects), config/features.ts, components/layout/navigation, features/account/components/academy-picker.tsx, features/competitions (academy-name-field, useAcademySuggestions)
acceptance: bjjeire-tests/specs/features/platform.md
status: living
---

# STC: Platform

**Requirements**: `bjjeire/requirements` · platform epic (`#9001`–`#9016` for sub-record 006; `#9110`–`#9113`, `#9130` and `#9050` for spec 007 slice 4. Provisional until the issues exist. The range continues for spec 005's later sub-records)

## User intent

The site shows only BJJ Éire's own competitions and merch. The Irish directory
of gyms, events, other organisers' competitions and other stores is retired:
old links land on a closure page, old API routes answered 410 for one release and are now removed,
competitors type their academy with suggestions, and the directory's data is
archived before it is dropped.

Narrative SSOT: [specs/features/platform.md](../../features/platform.md).
Design record: [specs/006-retire-irish-directory/](../../006-retire-irish-directory/spec.md).

## Acceptance criteria

### `#9001` — No Gyms or Events in the navigation (P1)

Given a visitor on any page,
When they look at the navigation,
Then there's no entry for Gyms, Events or About; Competitions shows while `Competitions` is on, and Shop while `Merch` is on.

**Owns**: T3 navigation unit test (`useNavItems`). T6 smoke.

### `#9002` — Old directory links land on the closure page (P1)

Given an old link to `/gyms`, `/events` or `/stores`, or anything under them,
When a visitor follows it,
Then they land on `/directory-closed`, which says the directory has closed and links to Competitions and Shop, with no error page, whichever switches are on.

**Owns**: T4 route integration test. T6 smoke.

### `#9003` — Competitions and Shop show only BJJ Éire's own (P1)

Given published BJJ Éire competitions and merch,
When a visitor opens Competitions or Shop,
Then they see only BJJ Éire's own competitions or merch, and sign-up and checkout work as before.

**Owns**: T6 acceptance (the existing competition and merch journeys). T4 page tests own the detail through `#9006` and `#9007`.

### `#9004` — Retired API routes are gone (P2)

Given a program calls `/api/v1/gym`, `/api/v1/bjjevent`, `/api/v1/store` or `/api/v1/competition`, or anything under them, on any method, with no token or any token, in read-only mode or not,
When the request arrives,
Then it is answered exactly as an address that never existed (the same status and problem type), and the published OpenAPI document lists none of those routes.

(Release 2.0.0 answered these with `410` `urn:bjjeire:directory-closed` for one release; tasks.md T055 removed them.)

**Owns**: T2 `RetiredDirectoryIT`. T0: the OpenAPI gate recorded the removal as an intended break.

### `#9005` — Site map and indexing list only live pages (P1)

Given the site map and the instructions to search engines,
When they're read,
Then `sitemap.xml` lists exactly `/`, `/competitions` and `/shop`. It does not list `/about` or `/unavailable`. The closure page and the old directory addresses carry `noindex` (meta tag and `X-Robots-Tag`).

**Owns**: T3 sitemap unit test; T4 closure page test (meta tag). The `Caddyfile` header is checked by review and `quickstart.md` § 2.

### `#9006` — Competitions has no directory (P1)

Given Competitions,
When a visitor opens it,
Then there's no list of other organisers' competitions and no search over them; the page shows BJJ Éire competitions, or its empty state when none are upcoming.

**Owns**: T4 `CompetitionsPage` integration test.

### `#9007` — Shop has no store directory (P1)

Given Shop,
When a visitor opens it,
Then there's no list of other stores and no store search; the page shows merch, or its empty state (the heading only, `#6003`) when no products are published.

**Owns**: T4 `ShopPage` integration test.

### `#9008` — The home address lands on a live page (P1)

Given a visitor opens `/` or an unknown address,
When the site decides where to send them,
Then they land on the first of Competitions or Shop that is switched on, and otherwise on `/unavailable`, never on a retired page and never on an About page (`#9163`).

**Owns**: T4 route integration test.

### `#9009` — A stale Shop search is dropped (P1)

Given an old link to Shop with a directory search or page in it (`/shop?search=x`),
When a visitor follows it,
Then they land on `/shop` without the directory's search or paging, the old entry replaced, with no error; any other query is kept.

**Owns**: T4 route integration test.

### `#9010` — The closure page works everywhere (P1)

Given the closure page,
When a visitor opens it in the light, dark or competition theme, or on a phone,
Then it's readable, and it links to Competitions and Shop only while each is on. It does not link to About (`#9163`).

**Owns**: T4 closure page test (themes, links). Phone width: QA and T6.

### `#9011` — The switch list drops the directory's switches (P2)

Given the list of switches `GET /api/v1/featureflag` publishes,
When a program reads it,
Then it lists `Competitions` and `Merch` only, and none of `BjjEvents`, `Gyms`, `Stores`, `GymsMap` or `EventsMap`. Spec 007 slice 1 names the competitions switch `Competitions` (`#9162`).

**Owns**: T2 `FeatureFlagIT`. T1 `FeatureFlagServiceTest` (a stale key in configuration is not served).

### `#9012` — Saved academies keep their names and teams (P1)

Given a competitor whose saved academy was picked from the directory,
When the directory is retired,
Then their profile, sign-ups, competitor lists and team points show the same academy name, and a sign-up keyed `gym:<id>` is rekeyed by its stored name so it joins the same team as the name typed later.

**Owns**: T2 `AcademyKeyMigrationIT` and `AccountIT`. T1 `TeamKeysTest`, `AcademyNamesTest`.

### `#9013` — Competitors type their academy, with suggestions (P1)

Given a competitor filling in their profile,
When they choose their academy,
Then they type the name and are offered up to ten matching names already shown on confirmed sign-ups (case, spacing and accents ignored), may pick one or keep their own text, and may choose no academy; a `gymId` is refused with 400 `ACADEMY_GYM_RETIRED`.

**Owns**: T2 `AcademySuggestionsIT` (the route) and `AccountIT` (the input); T4 profile page test (the picker); T0 Pact (`a request for academy suggestions`).

### `#9014` — The organiser's academy correction takes a typed name (P2)

Given an organiser merging or correcting academies on sign-ups,
When they save,
Then a typed target name is accepted on the same terms as a competitor's own choice, and `targetGymId` is refused with 400 `ACADEMY_GYM_RETIRED`.

**Owns**: T2 `AdminRegistrationIT`.

### `#9015` — The directory's data is archived (P2)

Given the release that retires the directory,
When it's prepared,
Then an archive of every gym, event, directory competition and store exists, and its counts match the live data at that moment.

**Owns**: operator run-book check ([docs/directory-archive.md](../../../docs/directory-archive.md)), not product behaviour.

### `#9016` — The live copies are dropped only with an archive (P2)

Given the archive exists and a later release confirms nothing reads the directory data,
When the organiser removes the live copies,
Then the archive remains and can be restored.

**Owns**: operator run-book check (`tools/directory-archive/drop-directory-collections.sh` refuses without an archive record).

### `#9140` — Mails and Stripe returns use the organisation (P1)

Given the organisation name, sender name and public URL are configured,
When an order is paid or a sign-up mail is sent, and when checkout opens,
Then the mail names the organisation and the sender, and the Stripe return URLs use the public URL.

**Owns**: T6 acceptance. T2 smoke: `OrganisationBrandingIT` (order checkout URLs and both mail senders).

### `#9141` — The header, title and footer wear the configured name (P1)

Given a valid runtime configuration,
When a visitor opens the site,
Then the header, the document title and the footer contact use the organisation name, logo and contact email, and copy written with `{orgName}` is filled.

**Owns**: T4 branding integration test.

### `#9142` — Missing or invalid settings stop the site (P1)

Given `/config.json` is missing the organisation name or contact email, or a URL or email in it is not valid,
When the browser loads it,
Then the visitor sees the configuration error and nothing else. Outside the `local` profile the API refuses to start when the name, slug, public URL or contact email is missing or not valid, and the failure names the property. An absent logo or favicon does not stop the site.

**Owns**: T3 runtime-config unit test (the rejection matrix). T2 smoke: `OrganisationSettingsIT`. T4 smoke: the configuration error page.

### `#9163` — No About page; an unavailable site says only that (P1)

Given competitions and the shop are both off, or the switch list fails to load,
When a visitor opens the home address or an unknown address,
Then they see `/unavailable`, which only says the site is unavailable. `/about` is an unknown address. The menu, the site map and the closure page do not offer About.

**Owns**: T6 acceptance. The changed `#9008` route cases stay on that issue's T4 test.

### `#9150` — A scheduled job takes effect once (P2)

Given several copies of the app,
When a scheduled job falls due (a lapsed sign-up hold),
Then the hold is released once and the job's body runs once. Every `@Scheduled` method carries `@SchedulerLock` with `lockAtMostFor`. The hold sweep does not send a mail.

**Owns**: T2 `HoldSweepLockIT`. T1 guard: `ScheduledWorkLockTest`.

### `#9151` — Private and live reads are not cached (P2)

Given a sign-up or an order,
When it changes,
Then the next admin read and the next account read return the change. Only the public-listing classes call `ApiCache.getOrCreate`.

**Owns**: T1 `PublicCacheCallerTest` (the allow-list). T2 `FreshPrivateReadIT` and `FreshOrderReadIT` (the read after a write).

### `#9152` — Each organisation's signals stand alone (P2)

Given the organisation's slug,
When the API handles a request,
Then the structured log line carries `tenant`, the metrics-port Prometheus scrape labels HTTP metrics with that tenant, and the OpenTelemetry resource has `bjjeire.tenant`.

**Owns**: T2 `TenantObservabilityIT`. The Grafana Organisation variable and the `tenant` alert labels live in `bjjeire-gitops`; they are not a test tier.

### `#9110` — An owner adds a location (P1)

Given an owner,
When they add a location with a name, address, country, time zone and currency,
Then it is listed and can be chosen when creating a competition or a product. The country is a real ISO 3166-1 alpha-2 code. A bad country, time zone or currency is 400. The same name again, ignoring case, is 409.

**Owns**: T2 `LocationIT`. T4 smoke: the locations page. T6 smoke.

### `#9111` — A date is shown in the location's time zone (P1)

Given a location outside Ireland,
When a visitor or the organiser views a competition day or a sign-up deadline that belongs to it,
Then the instant is shown in that zone and labelled with the IANA id. Ireland stays labelled "Irish time".

**Owns**: T2 `CompetitionLocationIT`. T4 smoke: the competition page and the competition form. T6 smoke.

### `#9112` — Closing a location keeps its history and stops new sales (P1)

Given a location with past records,
When an owner closes it,
Then new competitions and products there are refused, and the past records stay. A competition still to come, or a paid order not yet sent, refuses the close with `urn:bjjeire:location-in-use`.

**Owns**: T2 `LocationIT`.

### `#9113` — A competition belongs to its hosting location (P1)

Given an owner creating a competition,
When they choose the hosting location,
Then the competition stores that location and uses its time zone and currency. A product does the same. A missing location is 400. A closed location is 409 `urn:bjjeire:location-closed`.

**Owns**: T2 `CompetitionLocationIT`. T4 smoke: the competition form and the product form. T6 smoke.

### `#9130` — The move loses nothing (P1)

Given the records already stored,
When the API starts,
Then the counts of competitions, divisions, sign-ups, results, accounts, products and orders are unchanged, every location-owned row names the bootstrap location, and a second start changes nothing.

**Owns**: T2 `OrganisationDataMoveIT`. T6 smoke.

### `#9050` — A product belongs to one location, and a basket stays there (P1)

Given Merch is on,
When an owner publishes products,
Then they appear on that organisation's shop and each names one location. A checkout whose products name two locations is 409 `urn:bjjeire:locations-differ`.

**Owns**: T2 `OrderLocationIT`. T6 smoke.
