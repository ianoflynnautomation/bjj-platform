# Feature: Platform

**Status**: Living. Sub-record 006 of [specs/005-bjj-gym-platform/](../005-bjj-gym-platform/spec.md) is built: the Irish directory is retired ([specs/006-retire-irish-directory/](../006-retire-irish-directory/spec.md), [ADR-0020](../../docs/adr/0020-retire-the-irish-directory.md)). Spec 007 slice 2 is built: one frontend image, the organisation's name, logo and contact from runtime `/config.json` ([ADR-0026](../../docs/adr/0026-runtime-spa-config-and-tenant-branding.md)). Spec 007 slice 3 is built: scheduled work runs once, private reads are not cached, and logs, metrics and traces carry the tenant. Later slices (locations, staff, Stripe Connect) add to this spec.
**Database**: `shedLock`, owned by ShedLock ([shed-lock.md](../database-contracts/shed-lock.md)). Academy keys on `BjjEireCompetitionRegistration` ([bjjeire-competition-registration.md](../database-contracts/bjjeire-competition-registration.md)) and the academy on the account ([account.md](../database-contracts/account.md)). The directory's collections are withdrawn ([gym.md](../database-contracts/gym.md), [bjj-event.md](../database-contracts/bjj-event.md), [competition.md](../database-contracts/competition.md), [store.md](../database-contracts/store.md)) and archived by the operator ([docs/directory-archive.md](../../docs/directory-archive.md)).
**API**: `/api/v1/gym`, `/api/v1/bjjevent` and `/api/v1/store` answered `410 Gone` (`urn:bjjeire:directory-closed`) for release 2.0.0 and were then removed (tasks.md T055): they answer as any address that never existed. Spec 007 slice 1 gave `/api/v1/competition` to the competitions feature (`#9161`), including `GET /api/v1/competition/academies?q=`. `GET /api/v1/featureflag` lists `Competitions` and `Merch` only (`#9162`). Outside the `local` profile the API refuses to start without `bjjeire.organisation` name, slug, public URL and contact email (`#9142`). Order and sign-up mails and Stripe return URLs use those settings (`#9140`). Logs, the Prometheus scrape on the metrics port, and the OpenTelemetry resource carry the organisation slug as `tenant` / `bjjeire.tenant` (`#9152`).
**SPA routes**: `/directory-closed` (the closure page); `/gyms/*`, `/events/*`, `/stores/*` redirect there; `/` and unknown paths, including `/about`, go to the first of `/competitions` and `/shop` that is on, otherwise `/unavailable` (`#9008`, `#9163`). `/config.json` is public runtime configuration (`#9141`, `#9142`).
**Feature flags**: none of its own. The Competitions page follows the `Competitions` flag (`#9162`); Shop follows `Merch`. The directory's flags (`BjjEvents`, `Gyms`, `Stores`, `GymsMap`, `EventsMap`, and the directory's own `Competitions` switch) are removed. Both off, or a switch list that fails to load, shows `/unavailable` (`#9163`).
**Acceptance**: `bjjeire-tests/specs/features/platform.md` (scenarios written; not yet automated)
**Requirements**: `bjjeire/requirements` · platform epic (`#9001`–`#9016` for the retired directory; `#9140`–`#9142` and `#9163` for runtime branding; `#9150`–`#9152` for several copies). Overlay: [specs/stc/platform/](../stc/platform/spec.md)

BJJ Éire began as a directory of other people's gyms, events, competitions and
stores in Ireland. It now runs its own competitions and sells its own merch,
and is becoming a platform gyms run themselves on (spec 005). The directory is
retired: visitors see only BJJ Éire's own competitions and merch, old links
explain what happened, and the data is kept in an archive.

## Relationship to existing specs

- [gyms.md](gyms.md) and [events.md](events.md) are withdrawn. Their ids are kept.
- [competitions.md](competitions.md) Part 1 (the directory, `#3001`–`#3005`) is withdrawn; Competitions is BJJ Éire's own competitions. `#5008` (academy from the directory) is superseded by `#9013`.
- [shop.md](shop.md) Part 1 and User Story 4 (the store directory, `#4001`–`#4007`) are withdrawn; Shop is BJJ Éire merch.

## User Story 1 — The site no longer shows the directory (P1)

1. **`#9001`**: **Given** a visitor on any page, **When** they look at the navigation, **Then** there's no entry for Gyms, Events or About. Competitions shows while `Competitions` is on, and Shop while `Merch` is on.
2. **`#9003`**: **Given** published BJJ Éire competitions and merch, **When** a visitor opens Competitions or Shop, **Then** they see only BJJ Éire's own competitions or merch, and sign-up and checkout work as before.
3. **`#9006`**: **Given** Competitions, **When** a visitor opens it, **Then** there's no list of other organisers' competitions and no search over them. The page shows BJJ Éire competitions, earliest first, or "No Competitions Found" when none are upcoming, or an error with a retry when they can't be loaded.
4. **`#9007`**: **Given** Shop, **When** a visitor opens it, **Then** there's no list of other stores and no store search. The page shows merch, or only its heading when no product is published (`#6003`).
5. **`#9008`**: **Given** a visitor opens `/` or an unknown address (including `/about`), **When** the site decides where to send them, **Then** they land on Competitions or Shop, whichever comes first among those switched on, and otherwise on `/unavailable`. Never on a retired page, and never on an About page.

## User Story 2 — Old links and search results land somewhere useful (P1)

1. **`#9002`**: **Given** an old link to Gyms, Events or Stores, or anything under them, **When** a visitor follows it, **Then** they land on `/directory-closed`, which says "The BJJ Éire directory has closed" and links to Competitions and Shop. The old entry is replaced, so Back skips it. It works whichever switches are on.
2. **`#9009`**: **Given** an old link to Shop with a directory search or page in it, **When** a visitor follows it, **Then** they land on `/shop` without the directory's search or paging (any other query, such as a campaign tag, is kept), and see no error.
3. **`#9005`**: **Given** the site map and the instructions to search engines, **When** they're read, **Then** the site map lists `/`, `/competitions` and `/shop` only. It does not list `/about` or `/unavailable`. The closure page and the old addresses are marked not to be indexed (a `robots` meta tag on the page and an `X-Robots-Tag: noindex` header from the web server).
4. **`#9010`**: **Given** the closure page, **When** a visitor opens it in the light, dark or competition theme or on a phone, **Then** it's readable. It links to Competitions and Shop only while each is on, and it does not link to About.

## User Story 3 — Programs that called the directory are told it's gone (P2)

1. **`#9004`**: **Given** a program calls a retired directory address (list, single item, or a write), on any method, **When** the request arrives, **Then** it is not served and the published contract does not list it. For release 2.0.0 every such call got `410` with a problem document of type `urn:bjjeire:directory-closed`; from the next release the routes are removed and answer exactly as an address that never existed. Spec 007 slice 1 then serves the competitions feature at `/api/v1/competition` (`#9161`).
2. **`#9011`**: **Given** the list of switches the site publishes, **When** a program reads it, **Then** the switches for Gyms, Events, Stores and the two maps are not listed. The competitions switch is `Competitions` (`#9162`) and `Merch` is unchanged.

## User Story 4 — Competitors keep their academy (P1)

1. **`#9012`**: **Given** a competitor whose saved academy was picked from the directory, **When** the directory is retired, **Then** their profile, sign-ups, competitor lists and team points show the same academy name. Team keys are the academy name with case, spacing and accents ignored, so the same name typed later joins the same team.
2. **`#9013`**: **Given** a competitor filling in their profile, **When** they choose their academy, **Then** they type the name and are offered up to ten matching names already shown on confirmed sign-ups. They can pick a suggestion or keep their own text, and "No academy" is still offered. Suggestions are names only, never who uses them, and never a name held only on a private profile. A client that still sends a directory gym id gets 400 `ACADEMY_GYM_RETIRED`.
3. **`#9014`**: **Given** an organiser merging academy names on sign-ups, **When** they save, **Then** a typed target name is accepted on the same terms as a competitor's own choice, and a directory gym id gets 400 `ACADEMY_GYM_RETIRED`.

## User Story 5 — The directory's data is kept, not lost (P2)

1. **`#9015`**: **Given** the release that retires the directory, **When** it's prepared, **Then** an archive of every gym, event, directory competition and store exists, and its counts match the live data at that moment ([docs/directory-archive.md](../../docs/directory-archive.md)).
2. **`#9016`**: **Given** the archive exists and a later release confirms nothing reads the directory data, **When** the organiser removes the live copies, **Then** the archive remains and can be restored. The drop script refuses to run without an archive record.

## User Story 6 — The site wears the organisation's name (P1)

Spec 007 slice 2 ([ADR-0026](../../docs/adr/0026-runtime-spa-config-and-tenant-branding.md)). One frontend image. The public file `GET /config.json` carries `organisationName`, `logoUrl`, `faviconUrl`, `contactEmail`, `appUrl` and `apiUrl` (the origin in front of `/api/v1`; empty when the page and the API share a host), plus the public athlete, staff-issuer, social, beacon and local-sign-in settings. No secret. A missing file falls back to the Vite development variables. A file that is present but missing the organisation name or contact email, or that carries an invalid URL or email, is rejected.

1. **`#9140`**: **Given** an organisation's name and logo, **When** a visitor opens its site, **Then** the header, page titles and emails show that name, and nothing says "BJJ Éire" unless that is the configured name. When no logo is set, the header shows the name and no image. Order and sign-up mails use the configured sender name and organisation name. Stripe return URLs use `bjjeire.organisation.public-url`.
2. **`#9141`**: **Given** a valid `/config.json`, **When** the site starts, **Then** the header, the document title and the footer contact use `organisationName`, `logoUrl` and `contactEmail`. Copy written with `{orgName}` is filled with the organisation name.
3. **`#9142`**: **Given** `/config.json` is missing the organisation name or contact email, or a URL or email in it is not valid, **When** the browser loads it, **Then** the visitor sees a configuration error and nothing else. Outside the `local` profile the API refuses to start when the organisation name, slug, public URL or contact email is missing or not valid, and the failure names the property. An absent logo or favicon does not stop the site. A logo or favicon that is present but not a valid URL does.
4. **`#9163`**: **Given** competitions and the shop are both switched off, or the switch list fails to load, **When** a visitor opens the home address, **Then** they see a short page at `/unavailable` that only says the site is unavailable. The menu and the site map have no About entry. `/about` is an unknown address. The closure page does not link to About.

## User Story 7 — The platform stays correct on several copies (P2)

Spec 007 slice 3. One process serves one organisation. Several copies share its database. `bjjeire.tenant` is that organisation's slug (`BJJEIRE_TENANT`, or `BJJEIRE_ORGANISATION_SLUG`, or `bjjeire` when neither is set).

1. **`#9150`**: **Given** several copies of the app, **When** a scheduled job falls due, **Then** its effect happens once. Every `@Scheduled` method takes a ShedLock lock (`shedLock`) with `lockAtMostFor` above its worst run, so two copies that start the same job together run its body once. The hold sweep releases one lapsed unpaid sign-up and asks Stripe once. That sweep does not send a mail; the place is given back, as the competitions spec already says. A job that does send mail, such as the inactivity warning, sends it from the one copy that runs.
2. **`#9151`**: **Given** a sign-up or an order, **When** it changes, **Then** the next admin read and the next account read return the change. The short-lived cache is only for public listings: the upcoming competitions list, a published competition page, results and the leaderboard, academy suggestions, and the merch catalogue. A competitor list, a sign-up, an order, stock held for a checkout, and an account are read from the database. Those classes may still clear a public region after a write.
3. **`#9152`**: **Given** the organisation, **When** the API handles a request, **Then** each structured log line carries `tenant`, the Prometheus scrape on the metrics port (`GET /metrics`) labels HTTP metrics `tenant="<slug>"`, and the OpenTelemetry resource attribute `bjjeire.tenant` is that slug. The Grafana `tenant` variable and per-tenant alert labels are a follow-up in `bjjeire-gitops`.

## Edge cases

- Both competitions and merch switched off, or the switch list fails to load: `/` and an unknown address land on `/unavailable`. The page does not tell an organisation story and is not in the site map. The closure page still opens, with no About link (`#9163`, `#9010`).
- A saved academy whose directory gym no longer exists: the stored name is shown as stored.
- Two directory gyms with the same name now count as one academy; the organiser can split them with the team tools.
- The site map is a static file that lists `/competitions` and `/shop`. It is right only while both are on, so production switches competitions and merch on together; an environment with one of them off lists a page that redirects (`#9005`).
- Seeding loads no directory data; `seeder/data/` is empty and production has no seed.

## Out of scope

Locations, staff logins and Stripe Connect (later slices of spec 007). The Grafana `tenant` variable (a gitops follow-up of `#9152`). Using the directory archive. The competitions rename shipped in spec 007 slice 1. Scheduled work running once shipped in spec 007 slice 3.
