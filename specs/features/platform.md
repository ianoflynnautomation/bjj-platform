# Feature: Platform

**Status**: Living. Sub-record 006 of [specs/005-bjj-gym-platform/](../005-bjj-gym-platform/spec.md) is built: the Irish directory is retired ([specs/006-retire-irish-directory/](../006-retire-irish-directory/spec.md), [ADR-0020](../../docs/adr/0020-retire-the-irish-directory.md)). Spec 007 slice 2 is built: one frontend image, the organisation's name, logo and contact from runtime `/config.json` ([ADR-0026](../../docs/adr/0026-runtime-spa-config-and-tenant-branding.md)). Spec 007 slice 3 is built: scheduled work runs once, private reads are not cached, and logs, metrics and traces carry the tenant. Spec 007 slice 4 is built: the organisation has settings and locations, and existing competitions, sign-ups, products and orders name a location. Spec 007 slice 5 is built: the organisation issues its own staff logins (passkeys and emailed links), roles and locations limit every admin route, owners manage staff and support access, and Microsoft work tokens are no longer accepted ([ADR-0024](../../docs/adr/0024-per-tenant-staff-issuer.md); User Stories 11 and 12). Slice 6 (Stripe Connect) adds to this spec. Spec 009 renames the platform's infrastructure to `bjj-platform` ([specs/009-bjj-platform-rename/](../009-bjj-platform-rename/spec.md), [ADR-0028](../../docs/adr/0028-infrastructure-carries-the-platform-name.md)). Its records are in place. Slice 4 is built in this repo and ships with slices 3 and 5: the API reads its settings under `bjj-platform` (`BJJPLATFORM_*`) and refuses to start when only the old `BJJEIRE_*` names are set (`#9188`). The other slices have not shipped.
**Database**: `shedLock`, owned by ShedLock ([shed-lock.md](../database-contracts/shed-lock.md)). `OrganisationSettings` ([organisation-settings.md](../database-contracts/organisation-settings.md)) and `Location` ([location.md](../database-contracts/location.md)). Academy keys on `BjjEireCompetitionRegistration` ([bjjeire-competition-registration.md](../database-contracts/bjjeire-competition-registration.md)) and the academy on the account ([account.md](../database-contracts/account.md)). The directory's collections are withdrawn ([gym.md](../database-contracts/gym.md), [bjj-event.md](../database-contracts/bjj-event.md), [competition.md](../database-contracts/competition.md), [store.md](../database-contracts/store.md)) and archived by the operator ([docs/directory-archive.md](../../docs/directory-archive.md)).
**API**: `/api/v1/gym`, `/api/v1/bjjevent` and `/api/v1/store` answered `410 Gone` (`urn:bjjeire:directory-closed`) for release 2.0.0 and were then removed (tasks.md T055): they answer as any address that never existed. Spec 007 slice 1 gave `/api/v1/competition` to the competitions feature (`#9161`), including `GET /api/v1/competition/academies?q=`. `GET /api/v1/featureflag` lists `Competitions` and `Merch` only (`#9162`). Outside the `local` profile the API refuses to start without `bjj-platform.organisation` name, slug, public URL and contact email (`#9142`). Order and sign-up mails and Stripe return URLs use those settings (`#9140`). Logs, the Prometheus scrape on the metrics port, and the OpenTelemetry resource carry the organisation slug as `tenant` / `bjj_platform.tenant` (`#9152`). `GET /api/v1/organisation` is public. `GET` and `PUT /api/v1/organisation/admin` and the location writes need a staff owner; the location list also opens to a manager, for their locations (`#9110`, `#9102`). Staff routes: `/api/v1/staff/session/**` (link, link redeem, passkey options and sign-in, refresh, sign-out; public or the refresh cookie), `/api/v1/staff/me/**` (any staff token), `/api/v1/staff/admin/login/**` and `/api/v1/staff/admin/support-grant/**` (owner). Every admin route needs the role FR-001a lists: a refusal is 403 `urn:bjjeire:forbidden` with `reason` `role` or `location`. Staff routes are exempt from read-only mode. The served surface is `staff` in [contract.yaml](../stc/platform/contract.yaml). Organisation routes are not behind `Competitions` or `Merch`, and they are exempt from read-only mode.
**SPA routes**: `/directory-closed` (the closure page); `/gyms/*`, `/events/*`, `/stores/*` redirect there; `/` and unknown paths, including `/about`, go to the first of `/competitions` and `/shop` that is on, otherwise `/unavailable` (`#9008`, `#9163`). `/config.json` is public runtime configuration (`#9141`, `#9142`). `/admin/locations` is the locations page, shown while `Competitions` or `Merch` is on (`#9110`).
**Feature flags**: none of its own. The Competitions page follows the `Competitions` flag (`#9162`); Shop follows `Merch`. The directory's flags (`BjjEvents`, `Gyms`, `Stores`, `GymsMap`, `EventsMap`, and the directory's own `Competitions` switch) are removed. Both off, or a switch list that fails to load, shows `/unavailable` (`#9163`).
**Acceptance**: `bjjeire-tests/specs/features/platform.md` (scenarios written; not yet automated)
**Requirements**: `bjjeire/requirements` · platform epic (`#9001`–`#9016` for the retired directory; `#9140`–`#9142` and `#9163` for runtime branding; `#9150`–`#9152` for several copies; `#9110`–`#9113`, `#9130` and `#9050` for locations and the data move; `#9101`–`#9107` and `#9131`–`#9133` for staff logins and the identity move (spec 007 slice 5); `#9180`–`#9188` for the infrastructure rename (spec 009); provisional until the issues exist). Overlay: [specs/stc/platform/](../stc/platform/spec.md)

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

1. **`#9140`**: **Given** an organisation's name and logo, **When** a visitor opens its site, **Then** the header, page titles and emails show that name, and nothing says "BJJ Éire" unless that is the configured name. When no logo is set, the header shows the name and no image. Order and sign-up mails use the configured sender name and organisation name. Stripe return URLs use `bjj-platform.organisation.public-url`.
2. **`#9141`**: **Given** a valid `/config.json`, **When** the site starts, **Then** the header, the document title and the footer contact use `organisationName`, `logoUrl` and `contactEmail`. Copy written with `{orgName}` is filled with the organisation name.
3. **`#9142`**: **Given** `/config.json` is missing the organisation name or contact email, or a URL or email in it is not valid, **When** the browser loads it, **Then** the visitor sees a configuration error and nothing else. Outside the `local` profile the API refuses to start when the organisation name, slug, public URL or contact email is missing or not valid, and the failure names the property. An absent logo or favicon does not stop the site. A logo or favicon that is present but not a valid URL does.
4. **`#9163`**: **Given** competitions and the shop are both switched off, or the switch list fails to load, **When** a visitor opens the home address, **Then** they see a short page at `/unavailable` that only says the site is unavailable. The menu and the site map have no About entry. `/about` is an unknown address. The closure page does not link to About.

## User Story 7 — The platform stays correct on several copies (P2)

Spec 007 slice 3. One process serves one organisation. Several copies share its database. `bjj-platform.tenant` is that organisation's slug (`BJJPLATFORM_TENANT`, or `BJJPLATFORM_ORGANISATION_SLUG`, or `bjjeire` when neither is set).

1. **`#9150`**: **Given** several copies of the app, **When** a scheduled job falls due, **Then** its effect happens once. Every `@Scheduled` method takes a ShedLock lock (`shedLock`) with `lockAtMostFor` above its worst run, so two copies that start the same job together run its body once. The hold sweep releases one lapsed unpaid sign-up and asks Stripe once. That sweep does not send a mail; the place is given back, as the competitions spec already says. A job that does send mail, such as the inactivity warning, sends it from the one copy that runs.
2. **`#9151`**: **Given** a sign-up or an order, **When** it changes, **Then** the next admin read and the next account read return the change. The short-lived cache is only for public listings: the upcoming competitions list, a published competition page, results and the leaderboard, academy suggestions, and the merch catalogue. A competitor list, a sign-up, an order, stock held for a checkout, and an account are read from the database. Those classes may still clear a public region after a write.
3. **`#9152`**: **Given** the organisation, **When** the API handles a request, **Then** each structured log line carries `tenant`, the Prometheus scrape on the metrics port (`GET /metrics`) labels HTTP metrics `tenant="<slug>"`, and the OpenTelemetry resource attribute `bjj_platform.tenant` is that slug. The API dashboard has an Organisation variable (`label_values(tenant)`), and the API and MongoDB alerts carry `tenant`.

## User Story 8 — An organisation has locations (P1)

Spec 007 slice 4. An owner adds the organisation's gyms as locations, each with its address, country, time zone and currency, and changes or closes them. Dates and prices follow the location. Until the staff slice, "owner" is today's writer scope. Choosing a location when scoping staff, and paying a location's own Stripe account, wait for later slices. The payment mode stays `CENTRAL`; a settings write does not change it.

1. **`#9110`**: **Given** an owner, **When** they add a location with a name, address, country, time zone and currency, **Then** it is listed and can be chosen when creating a competition or a product. The country must be a real ISO 3166-1 alpha-2 code, stored in upper case. A time zone that is not an IANA id, or a currency that is not ISO 4217, is refused. The same name again, ignoring case, is refused. Staff scoping of that location is a later slice.
2. **`#9111`**: **Given** a location in a time zone other than Ireland's, **When** a visitor or the organiser views a date that belongs to it (the competition day, the sign-up window), **Then** it is shown in that location's time zone and labelled with the IANA id. `Europe/Dublin`, and a competition that names no zone, stay labelled "Irish time".
3. **`#9112`**: **Given** a location with past sign-ups and orders, **When** an owner closes it, **Then** nothing new can be sold there, and every past record stays. Closing is refused while a competition there is still to come (not cancelled, not finished, and its day is today or later in that zone) or a paid order there has not been sent (`CONFIRMED`). A location that is already closed is refused as a conflict. History stays listed.
4. **`#9113`**: **Given** an owner creating a competition, **When** they choose the hosting location, **Then** the competition belongs to that location and uses its time zone and currency. A product does the same for the location it is sold from. Paying that location's own account waits for the payments slice. A competition or product create with no location is refused. A closed location cannot take a new one.

`GET /api/v1/organisation` returns the name, logo, favicon, contact email and the currency of the first open location by name (else any location, else `EUR`). `PUT /api/v1/organisation/admin` changes the name, logo, favicon and contact email. The slug stays. A logo or favicon must be https, and that check happens before the version check.

## User Story 9 — Existing records name a location, and a shop order stays in one (P1)

Spec 007 slice 4, the data half of the move, and the shop's location rule. The first-owner invitation (`#9132`) waits for the staff slice.

1. **`#9130`**: **Given** the competitions, divisions, sign-ups, results, accounts, products and orders already stored, **When** the API starts, **Then** those counts are the same after the move as before it. Every competition, sign-up, product and order that had no location now names the bootstrap location. A second start changes nothing and logs that there was nothing to move. The move does not rewrite any other field, including a currency already stored.
2. **`#9050`**: **Given** Merch is on, **When** an owner publishes products, **Then** they appear on that organisation's shop and each belongs to one location. A checkout whose products name two locations is refused with `urn:bjjeire:locations-differ` before any stock is held. Products that have no location yet can still be bought together.

## User Story 10: The platform has one name, and BJJ Éire keeps its own (P1)

Spec 009 ([ADR-0028](../../docs/adr/0028-infrastructure-carries-the-platform-name.md)). **Partly built**: this is the rule the slices build to. The API's settings prefix is built (slice 4, shipping with slices 3 and 5). Until the other slices land, the repos and environments still use `bjjeire` and `bjj-eire`. The software and its delivery are the platform, named `bjj-platform`, and "BJJ Platform" in prose. That covers repos, images, charts, clusters, resource groups, namespaces, databases, Flux objects, labels, alerts and the API's settings prefix (`bjj-platform`, environment form `BJJPLATFORM_*`). BJJ Éire is one organisation on the platform. Its name, slug (`bjjeire`), domains (`bjjeire.com`), contact email and mail sender are tenant data, set per environment, and they do not change.

Kept on purpose (FR-006):
- the BJJ Éire organisation's values;
- names owned by outside systems: the `MyBjjEire` GitHub team, the `bjjeire` GitHub App, the `bjjeire/requirements` GitLab project, and the Entra identifier URIs `api://bjjeire-*` (the app registrations' display names change, the URIs do not);
- repositories outside this rename, such as `bjjeire-terraform-gitops-bootstrap` (formerly `…-gitops-flux-bootstrap`);
- the hand-made Entra groups `grp-bjjeire-aks-admins` and `grp-bjjeire-internal-users`, until the owner renames them;
- the local clone folders and `BJJ_EIRE_*_ROOT`;
- the app's code names (`com.bjjeire`, `BjjEire*` types, `src/bjjeire-*`, `urn:bjjeire:*`, the `BjjEireCompetition*` collections);
- release history (changelogs, released tags, accepted ADRs and closed design records).

1. **`#9180`**: **Given** the gitops, deploy and tests repos after the rename, **When** someone searches them for the old platform name in any spelling, **Then** every match is on the keep list or in release history.
2. **`#9181`**: **Given** a folder, file, Flux object, chart, label, alert or dashboard whose name meant the platform, **When** the rename lands, **Then** it is named with `bjj-platform`, and prose that named the platform says "BJJ Platform".
3. **`#9182`**: **Given** each cluster after the rename, **When** Flux reconciles, **Then** every Kustomization and HelmRelease is ready, and visitors, competitors and organisers notice no difference.
4. **`#9183`**: **Given** a pull request labelled for a preview, **When** the preview pipeline runs, **Then** the preview is created under its new names, validated and destroyed.
5. **`#9184`**: **Given** the renamed charts, **When** a chart change merges in the deploy repo, **Then** release-please opens a release under the new name, the umbrella chart publishes as `bjj-platform`, and the gitops repo pins and pulls it.
6. **`#9185`**: **Given** any other repo that names a renamed object, **When** the rename lands, **Then** its references change in step.
7. **`#9186`**: **Given** the BJJ Éire organisation's values in each environment, **When** the rename lands, **Then** its name, slug, domains and contact email are unchanged and the site still presents itself as BJJ Éire.
8. **`#9187`**: **Given** an environment moved to its renamed cluster, namespace and database, **When** the move is complete, **Then** it is served from `aks-bjj-platform-<env>-sdc-01`, namespace `bjj-platform-app` and database `bjj_platform_<env>`, filled by the seeder, and the old cluster and resource group are gone.
9. **`#9188`**: **Given** the API configured only with the old `BJJEIRE_*` setting names, **When** it starts outside the `local` profile, **Then** it refuses to start and names the missing organisation settings. With the `BJJPLATFORM_*` names it starts ([contracts/settings.md](../009-bjj-platform-rename/contracts/settings.md)).

## User Story 11 — Owners manage their own staff (P1)

Spec 007 slice 5 ([ADR-0024](../../docs/adr/0024-per-tenant-staff-issuer.md)). The organisation is the issuer of its own staff logins. Staff sign in with a passkey, or with a link mailed to them for the first sign-in and as the fallback; no password is stored. The tenant API no longer accepts Microsoft work (workforce) tokens: an Entra token is 401 on every route. Roles follow FR-001a, location scope follows each login's locations, and personal details follow FR-001b. An operator reaches the organisation only through an owner's support grant.

Role table (FR-001a). Anything not listed is refused with 403 `urn:bjjeire:forbidden` and `reason` `role`; a record at a location outside the staff member's locations is refused with the same type and `reason` `location`. A list shows only the staff member's locations. An owner has every location.

| Role | Competitions | Sign-ups and results | Shop | Money | Staff, locations, accounts, settings |
|---|---|---|---|---|---|
| Owner | create, edit, publish, finish, cancel | view, move, cancel and refund; record results; merge teams | products, stock, photos; orders, dispatch | refunds; the shop dashboard, order summary and competition summary | manage all |
| Manager | as owner | as owner | as owner | as owner, for their locations | view their locations only |
| Coach | view | view (no personal details); record results; merge teams | none | none | none |
| Front desk | none | view (no personal details) | view orders (delivery name, address and items only); dispatch | none | none |

1. **`#9101`**: **Given** an owner, **When** they invite a person by email with a display name, a role and, unless the role is owner, at least one open location, **Then** the person is mailed a link that works once within 7 days. Redeeming it signs them in and makes the login active; the site then asks them to register a passkey, and from then on they sign in with it. A sign-in link can be asked for at any time: the answer is always 202, and an active login is mailed a link that works once within 15 minutes. An owner's location list is always empty. An email already invited or active is 409.
2. **`#9102`**: **Given** a staff member scoped to some locations, **When** they open any staff page or call any staff route, **Then** they see only those locations' competitions, sign-ups, products, orders and figures, and a record at any other location is refused with `reason` `location`. Creating a competition or a product at another location is refused the same way.
3. **`#9107`**: **Given** a coach or front-desk login, **When** they read sign-ups (per competition, across competitions, or as CSV) or orders (list or CSV), **Then** no athlete's email, phone or date of birth is present, and no address except, for front desk, an order's delivery name, address and items. An owner or a manager (at their locations) sees them all.
4. **`#9103`**: **Given** a staff member, **When** they try something their role does not allow (a coach opening the shop, a front-desk login editing a competition, a manager managing staff or locations), **Then** it is refused with `reason` `role` and nothing changes.
5. **`#9104`**: **Given** an organisation with one active owner, **When** anyone demotes or removes that owner, **Then** it is refused with 409 `urn:bjjeire:last-owner`. Two owners demoting each other at the same moment leave one owner.
6. **`#9105`**: **Given** an owner removes a staff member or changes their role or locations, **When** that person next calls the API with a token issued before the change, **Then** the call follows the new role and locations within one minute (at once on the copy that made the change), and a removed person is 401 and can no longer sign in or refresh.
7. **`#9106`**: **Given** an operator needs to help, **When** an owner grants support access for 1 to 8 hours, **Then** the operator is mailed a support link, and while the grant lasts can do everything an owner can do except grant or end support access and invite, change or remove staff logins, so no standing login outlives the grant. The grant ends on its own at its end time, or when the owner ends it; the operator's next call is then 401. Every call the operator makes is in the audit log with the grant id, and the owner can list the grants and read each one's record.

Sessions: an access token lasts 15 minutes. A rotating refresh token in an `HttpOnly`, `Secure`, `SameSite=Strict` cookie, path `/api/v1/staff/session`, keeps a staff sign-in for 12 hours; presenting a refresh token that was already exchanged ends the whole session. Signing out ends it too. Local development signs staff in without a passkey: `POST /api/v1/local-sign-in` with a staff email (or none, for the first active owner) under the guard of ADR-0014.

## User Story 12 — Athletes and the organiser after the move (P1)

Spec 007 slice 5, the identity half of the move (US4).

1. **`#9131`**: **Given** an athlete with an account, **When** they sign in after the move, **Then** they use the same athlete sign-in as before and see the same profile, sign-ups, medals and orders. Nothing about the account changes.
2. **`#9132`**: **Given** `bjj-platform.bootstrap.owner-email` is set and the organisation has no owner, **When** the API starts, **Then** that email is invited as the first owner once, even when two copies start together. A second start sends nothing, and an existing staff login with that email that is not removed is left as it is. With the invitation redeemed, the organiser signs in as owner and every admin task they had still works.
3. **`#9133`**: **Given** an athlete signed in with the athlete sign-in, **When** they call any staff route, **Then** it is refused: their token carries the account role and nothing else, and no staff right anywhere.

## User Story 13 — Money goes to the organisation's own payment account (P1)

Spec 007 slice 6 ([ADR-0025](../../docs/adr/0025-stripe-connect-standard-direct-charges.md), research R10). Sign-ups and orders are direct charges on the organisation's own connected Stripe account. The owner connects it from **Admin → Payments** (`/admin/payments`): one central account, or one per location (`paymentMode`). The platform fee is one rule for every organisation, set by the operator in basis points (`bjj-platform.payments.fee-basis-points`), and is 0% for now; at 0 no application fee is asked of Stripe. Every Checkout Session, its payment and every refund carry `bjjeireKind`, `orgSlug` and `locationId`. Each payment stores the account it was taken on (`stripeAccount`) and the fee (`applicationFeeCents`). Until an organisation connects a central account, central payments are taken on the platform's own account, as before.

Stripe's events for connected accounts arrive at the platform's Connect webhook, `/api/v1/stripe/connect-webhook`, which the tenant API hosts until sub-record 008 moves it to the control plane. A signed delivery confirms nothing by itself: the API fetches the event again from Stripe by id on that account, ignores accounts the organisation does not hold, and hands it to the same sign-up and shop handlers and idempotency ledgers as the platform webhooks. `/internal/v1/stripe-events` takes an event id and account from the control plane with its service token; it refuses every call until 008 sets the token.

1. **`#9120`**: **Given** an owner, **When** they open Payments and connect the central account or a location's, **Then** Stripe's onboarding opens; the account shows "Waiting for Stripe" until Stripe reports it can take charges, then "Connected". The platform fee (0%) is shown before anything is sold. Payments are the owner's alone: a manager, coach or front desk is refused.
2. **`#9121`**: **Given** a connected account, **When** a competitor pays for a sign-up, **Then** the payment goes to the competition location's account (or the central one), the fee is deducted when above 0, and the sign-up is confirmed only by an event fetched from Stripe. A redelivered event applies once.
3. **`#9051`**: **Given** a shopper, **When** they pay for an order, **Then** the payment goes to the selling location's account (or the central one), stock falls once Stripe confirms, and the order is in the admin list, whose data names the account, and on the dashboard.
4. **`#9122`**: **Given** a paid sign-up or order, **When** staff with the right role refund it, **Then** the refund comes from the account that took the payment, whatever the mode is now; a payment taken before any account was connected is refunded from the platform account. The fee stays with the platform, as Stripe does by default.
5. **`#9123`**: **Given** per-location payments, **When** a location has no connected account, **Then** a sign-up or an order there is refused with 409 `urn:bjjeire:payment-account-missing` before anything is held or charged, and Payments tells the owner that location cannot sell.
6. **`#9124`**: **Given** an owner, a location manager and a coach, **When** each opens the sales figures, **Then** the owner sees every account's figures, the manager only their locations', and the coach none. The admin sign-up and order data name the account paid into and the fee taken (shown on screen in a later change).
7. **`#9125`**: **Given** an owner switching between a central account and accounts per location, **When** they confirm the switch, **Then** new sales go to the new accounts and payments already taken stay with the account that received them. The switch names the locations that would sell nothing, and is refused without the confirmation.

## Edge cases

- Both competitions and merch switched off, or the switch list fails to load: `/` and an unknown address land on `/unavailable`. The page does not tell an organisation story and is not in the site map. The closure page still opens, with no About link (`#9163`, `#9010`).
- A saved academy whose directory gym no longer exists: the stored name is shown as stored.
- Two directory gyms with the same name now count as one academy; the organiser can split them with the team tools.
- The site map is a static file that lists `/competitions` and `/shop`. It is right only while both are on, so production switches competitions and merch on together; an environment with one of them off lists a page that redirects (`#9005`).
- Seeding loads no directory data; `seeder/data/` is empty and production has no seed.
- A staff member whose locations are all closed signs in and sees empty lists; the admin overview says their locations are closed.
- An invitation not redeemed in 7 days stops working; the owner sends a new one, which also voids the old link.
- A staff member who loses their passkey device signs in with an emailed link and registers a new one; they or the owner can remove the old one.
- A coach who also competes has a staff login and an athlete sign-in, kept apart. Neither grants the other's rights (`#9133`).
- A support grant that ends mid-session: the operator's next call is 401.
- An owner who leaves Stripe's onboarding unfinished sees "Waiting for Stripe" and continues from the same account; a second click never opens a second account.
- A Connect event for an account the organisation does not hold, or one Stripe no longer has, is acknowledged and changes nothing.

## Out of scope

Federating staff sign-in to a chain's own identity provider. Support grants requested by the control plane (sub-record 008). Using the directory archive. The competitions rename shipped in spec 007 slice 1. Scheduled work running once shipped in spec 007 slice 3. Locations and the data move shipped in spec 007 slice 4. Returning the platform fee on a refund (a decision for when a rate above 0% is set). The control plane's Connect router (sub-record 008).
