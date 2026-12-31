---
feature: platform
ssot: specs/features/platform.md
database: OrganisationSettings and Location (specs/database-contracts/organisation-settings.md, location.md); featureSettings (feature-settings.md); StaffLogin, StaffCredential, StaffLink, StaffSession, StaffCeremony, SupportGrant (staff-login.md, staff-credential.md, staff-link.md, staff-session.md, staff-ceremony.md, support-grant.md); academy keys on BjjEireCompetitionRegistration; specs/database-contracts/bjjeire-competition-registration.md, account.md
api_package: com.bjjeire.api.staff, com.bjjeire.api.common (StaffRole, StaffPermission, StaffAccess), com.bjjeire.api.organisation, com.bjjeire.api.web (FeatureFlag), com.bjjeire.api.feature, com.bjjeire.api.competition (AcademyNames, academy suggestions), com.bjjeire.api.account and com.bjjeire.api.registration (academy input), com.bjjeire.api.config (SecurityConfig, ReadOnlyModeFilter, MongoIndexInitializer)
spa: src/bjjeire-app/src/lib/staff-auth.ts, lib/webauthn.ts, features/staff, pages/StaffSignInPage.tsx, StaffSignInLinkPage.tsx, AdminStaffPage.tsx, AdminFeaturesPage.tsx, features/admin (role-aware tabs and frame), features/features-admin, features/feature-flags, pages/DirectoryClosedPage.tsx, config/paths.ts (legacyRedirects), config/features.ts, components/layout/navigation, features/account/components/academy-picker.tsx, features/competitions (academy-name-field, useAcademySuggestions)
acceptance: bjjeire-tests/specs/features/platform.md
status: living
---

# STC: Platform

**Requirements**: `bjjeire/requirements` · platform epic (`#9001`–`#9016` for sub-record 006; `#9110`–`#9113`, `#9130` and `#9050` for spec 007 slice 4; `#9101`–`#9107` and `#9131`–`#9133` for spec 007 slice 5; `#9120`–`#9125` and `#9051` for spec 007 slice 6; spec 009 `#9180`–`#9188`; User Story 14 (themes) `#9190`–`#9199`; spec 010 slice S1 `#9200`–`#9206`. Provisional until the issues exist. The range continues for spec 005's later sub-records)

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
When a visitor opens it in the light or dark theme, or on a phone,
Then it's readable, and it links to Competitions and Shop only while each is on. It does not link to About (`#9163`).

**Owns**: T4 closure page test (themes, links). Phone width: QA and T6.

### `#9011` — The switch list drops the directory's switches (P2)

Given the list of switches `GET /api/v1/featureflag` publishes,
When a program reads it,
Then it lists `Competitions`, `Merch` and the Gym and Insights switches of spec 010, and none of `BjjEvents`, `Gyms`, `Stores`, `GymsMap` or `EventsMap`. Spec 007 slice 1 names the competitions switch `Competitions` (`#9162`).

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
Then the visitor sees the configuration error and nothing else. Outside the `local` profile the API refuses to start when the name, slug, public URL or contact email is missing or not valid, and the failure names every such property. An absent logo or favicon does not stop the site.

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
Then the structured log line carries `tenant`, the metrics-port Prometheus scrape labels HTTP metrics with that tenant, and the OpenTelemetry resource has `bjj_platform.tenant`.

**Owns**: T2 `TenantObservabilityIT`. The Grafana Organisation variable and the `tenant` alert labels live in `bjjeire-gitops`; they are not a test tier.

### `#9110` — An owner adds a location (P1)

Given an owner,
When they add a location with a name, address, country, time zone and currency,
Then it is listed and can be chosen when creating a competition or a product. The country is a real ISO 3166-1 alpha-2 code. A bad country, time zone or currency is 400, and so is a currency without exactly two decimal places (JPY, KWD) or one Stripe charges without decimals (MGA). The form names each refused field. The same name again, ignoring case, is 409.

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
Then the competition stores that location and uses its time zone and currency, which the fee label names; a finished or cancelled competition keeps the currency it was charged in. A product does the same with its price label. A missing location is 400. A closed location is 409 `urn:bjjeire:location-closed`.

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

## Spec 007 slice 5: owners manage their own staff

The organisation issues its own staff tokens (ADR-0024). Microsoft work tokens are 401 everywhere. Living story: User Stories 11 and 12 in [specs/features/platform.md](../../features/platform.md). Served surface: `staff` in [contract.yaml](contract.yaml).

### `#9101` — An owner invites staff, who sign in with a passkey (P1)

Given an owner,
When they invite a person by email with a name, a role and, unless owner, at least one open location,
Then the person is mailed a link that works once within 7 days; redeeming it signs them in and activates the login, the site offers to register a passkey, and from then on they sign in with it. A sign-in link request is always 202 and mails only an active login.

**Owns**: T2 `staff/StaffSignInIT` (the WebAuthn4J test authenticator registers and signs in; links work once; link lifetimes of 7 days and 15 minutes, sign-ins of 12 hours; another site's passkey answer and an unknown passkey are 401; refresh rotation and reuse end the sign-in). The SPA's sign-in page, link page and passkey registration are T4 `pages/__tests__/staff-sign-in.integration.test.tsx` with WebAuthn faked, and `lib/__tests__/staff-auth.integration.test.ts` for the session. T6 drives a real passkey in Chromium's virtual authenticator.

### `#9102` — A staff member sees only their locations (P1)

Given a staff member scoped to some locations,
When they list or open any record,
Then lists hold only their locations' records, and a record elsewhere is 403 with `reason` `location`.

**Owns**: T2 `staff/StaffScopeIT` (lists, refusals with reason `location`, work at their own location). A competition or product elsewhere, opened by its address, is T4 `pages/__tests__/admin-competition-page.integration.test.tsx` and `pages/__tests__/admin-shop-products.integration.test.tsx`.

### `#9107` — Coaches and front desk see no personal details (P1)

Given a coach or a front-desk login,
When they read sign-ups or orders, or their CSV,
Then no email, phone, date of birth, profile gender or belt is present, nor any amount, platform fee or Stripe account, and front desk sees an order's delivery name, address and items only. The division, the profile mismatch flag and the payment and refund status stay.

**Owns**: T2 `staff/StaffScopeIT` (`#9107` cases). T4 smoke `pages/__tests__/admin-roles.integration.test.tsx`: the lists read well with those fields absent.

### `#9103` — A role is refused what it does not allow (P1)

Given a staff member,
When they try something their role does not allow under FR-001a,
Then it is 403 with `reason` `role` and nothing changes.

**Owns**: T2 `staff/StaffRoleIT` (every route family × every role, from `StaffPermission`), with T1 `common/StaffPermissionTest` for the table itself. The SPA's role-aware tabs and "not allowed" page are T4 `pages/__tests__/admin-roles.integration.test.tsx`.

### `#9104` — An organisation always keeps an owner (P1)

Given one active owner,
When anyone demotes or removes them, including two owners demoting each other at once,
Then it is 409 `urn:bjjeire:last-owner` and one owner remains.

**Owns**: T2 `staff/StaffManagementIT` (`#9104` cases, including the concurrent demotions). The SPA shows the refusal: `pages/__tests__/admin-staff.integration.test.tsx`.

### `#9105` — A role change or removal applies within a minute (P1)

Given an owner changes or removes a login,
When that person next calls with an older token,
Then the call follows the change (at once on the copy that made it, within 30 seconds on another), and a removed person is 401 and cannot refresh.

**Owns**: T2 `staff/StaffManagementIT` (`#9105` cases) for the request path; T1 `staff/StaffDirectoryTest` for the 30-second cache with a moving clock.

### `#9106` — Support access is granted, recorded and ended by the owner (P1)

Given an owner grants an operator support access for 1 to 8 hours,
When the operator acts,
Then they act as an owner except for support grants, changes to staff logins and the feature switches (so no standing login outlives the grant), every request is recorded with the grant id, and the grant ends at its end time or when the owner ends it, after which the operator is 401.

**Owns**: T2 `staff/StaffManagementIT` (`#9106` cases, including `shouldRefuseAnOperatorEveryChangeToStaffLogins` and `shouldRefuseAnOperatorTheFeatureSwitches`). The owner's support panel and the operator's read-only staff list is T4 `pages/__tests__/admin-staff.integration.test.tsx`; the missing Features tab is T4 `pages/__tests__/admin-roles.integration.test.tsx`.

### `#9131` — Athletes sign in to the same account after the move (P1)

Given an athlete with an account,
When they sign in after the move,
Then the same athlete sign-in finds the same account, unchanged.

**Owns**: T2 `staff/StaffManagementIT.shouldSignAnAthleteInToTheSameAccountAfterTheMove`.

### `#9132` — The first owner is invited once; work tokens are refused (P1)

Given `bjj-platform.bootstrap.owner-email` and no owner,
When the API starts,
Then that email is invited as owner once, even when two copies start together, and a second start sends nothing. An existing staff login with that email that is not removed is left as it is. A Microsoft work token is 401 on every route.

**Owns**: T2 `staff/StaffManagementIT` (`#9132` cases); local staff sign-in under ADR-0014 in T2 `config/LocalSignInIT`.

### `#9133` — An athlete token has no staff right (P1)

Given an athlete token,
When it calls any staff route,
Then it is 403: it carries `ROLE_ACCOUNT` and nothing else.

**Owns**: T1 `config/IssuerAwareAuthoritiesConverterTest` (`#9133`), with T2 `staff/StaffManagementIT.shouldGiveAnAthleteTokenNoStaffRight`.

## Spec 009: the platform's infrastructure carries the platform name

Design record: [specs/009-bjj-platform-rename/](../../009-bjj-platform-rename/spec.md).
Decision: [ADR-0028](../../../docs/adr/0028-infrastructure-carries-the-platform-name.md).
The platform's own names become `bjj-platform` ("BJJ Platform" in prose). The BJJ Éire
organisation keeps its name, slug, domains and contact email, which are tenant data.

### `#9180` — No old platform name is left in the delivery repos (P1)

Given the gitops, deploy and tests repos after the rename,
When someone searches them case-insensitively for `bjjeire`, `bjj-eire`, `BjjEire`, `BJJ Éire` or `BJJ Eire`,
Then every match is on the keep list (FR-006) or in release history (FR-008).

**Owns**: repo name check. `scripts/check-platform-name.sh` in `bjjeire-gitops` and `bjjeire-deploy`, and `npm run check:platform-name` in `bjjeire-tests`, each a required CI job.

### `#9181` — Names that meant the platform say `bjj-platform` (P1)

Given a folder, file, Flux object, chart, label, alert or dashboard whose name meant the platform,
When the rename lands,
Then it is named with `bjj-platform`, and prose that named the platform says "BJJ Platform".

**Owns**: repo name check (the same scripts as `#9180`), with review of the renamed objects against `data-model.md`. Terraform naming is checked by `terraform test`.

### `#9182` — Every cluster reconciles and the site works as before (P1)

Given each cluster after the rename,
When Flux reconciles,
Then every Kustomization and HelmRelease is ready, and visitors, competitors and organisers notice no difference on the site.

**Owns**: T6 acceptance (the existing smoke, competition and merch journeys, run against each environment after it moves). Flux readiness is quickstart step 2.5.

### `#9183` — A preview is created, validated and destroyed under the new names (P1)

Given a pull request labelled for a preview,
When the preview pipeline runs,
Then the preview is created under its new names, validated and destroyed, with no step still waiting on an old name.

**Owns**: preview pipeline (`pr-env-validation.yml` and `destroy-ephemeral-env.yml` on a labelled pull request).

### `#9184` — The renamed chart releases and the gitops repo pins it (P1)

Given the renamed charts,
When a chart change merges in the deploy repo,
Then release-please opens a release under the new name, the chart publishes as `oci://ghcr.io/ianoflynnautomation/bjj-platform`, and the gitops repo pins and pulls it.

**Owns**: deploy release pipeline (release-please and `publish-chart.yml`), then the gitops `OCIRepository` reconciling.

### `#9185` — Other repos follow every renamed name (P1)

Given any other repo that names a renamed object (the app repo's CI workflows, the tests repo, the terraform repo's docs),
When the rename lands,
Then those references change in step, so nothing waits on, pulls or links to the old name.

**Owns**: repo name check. Before the slice 3–5 pull requests merge, tasks.md T050 searches this repo's workflows, compose files and API resources, then runs the `#9180` search over the terraform and tests repos.

### `#9186` — BJJ Éire stays itself (P2)

Given the BJJ Éire organisation's values in each environment,
When the rename lands,
Then its name, slug, domains and contact email are unchanged and the site still presents itself as BJJ Éire.

**Owns**: T6 acceptance (`bjjeire-tests/tests/features/platform/platform-rename.ui.acceptance.spec.ts`, scenario 14 in `bjjeire-tests/specs/features/platform.md`). It reads the expected name and contact email from the suite's environment profile, which mirrors the overlay, not from `/config.json`. The values are compared before and after in the gitops overlays (tasks.md T029, T040).

### `#9187` — Each environment runs on its renamed cluster, namespace and database (P1)

Given an environment moved to its renamed cluster, namespace and database,
When the move is complete,
Then the site is served from `aks-bjj-platform-<env>-sdc-01`, namespace `bjj-platform-app` and database `bjj_platform_<env>`, filled by the seeder, and the old cluster and resource group are destroyed.

**Owns**: quickstart step 2.5, run by the owner in each environment. The terraform plan and `terraform test` (workload-identity subjects) are the prerequisite.

### `#9188` — The API reads only the new setting names (P1)

Given the app configured only with the old `BJJEIRE_*` setting names,
When it starts outside the `local` profile,
Then it refuses to start and names the missing `bjj-platform.organisation` settings.
Given only the new `BJJPLATFORM_*` names,
Then it starts and binds the configured organisation, which the start-up settings move, mails and Stripe return URLs use. (`/config.json` is served by the SPA container from its own `APP_*` settings, which this rename does not change.)

**Owns**: T2 `OrganisationSettingsIT` (both cases, `@Tag("#9188")`). Both cases load the API's real `application.yml` under a process environment holding only one set of names. The old-names case is the one that depends on that file: it proves no placeholder still reads `BJJEIRE_*`, because the failure names all four organisation settings. The new-names case proves the names bind. The names are in [contracts/settings.md](../../009-bjj-platform-rename/contracts/settings.md).

## Spec 007 slice 6: money goes to the organisation's own payment account

[ADR-0025](../../../docs/adr/0025-stripe-connect-standard-direct-charges.md), research R10. Direct charges on the organisation's connected Stripe account; the platform fee is one rule for every organisation, 0% for now. Until sub-record 008 the tenant API hosts the platform's Connect webhook itself and re-reads every event from Stripe by id.

### `#9120` — An owner connects a payment account and sees the fee first (P1)

Given an owner,
When they open the payments settings and connect the central account or a location's account,
Then Stripe onboarding opens, the account shows as waiting until Stripe reports charges enabled, and then as connected. The platform fee (0% for now) is shown before anything is sold. A manager, coach or front desk is refused (`reason` `role`). Stripe being unreachable is 502 `payment-unavailable` and stores no account; a retry reuses the stored request key. Stripe answering with a refusal is 502 `payment-setup-refused`: the owner is told that Stripe refused and that the platform's Stripe setup needs attention, not to try again. The refused request key is dropped, because Stripe replays a refusal for its key, so the next try can succeed once the cause is fixed.

**Owns**: T1 `organisation/StripeConnectGatewayImplTest` (the Accounts v2 request, and which answers are refusals); T2 `organisation/PaymentSettingsIT` (`#9120` cases) and `organisation/ConnectEventIT.shouldConnectAPendingAccountWhenStripeReportsChargesEnabled`; T4 `pages/__tests__/admin-payments-page.integration.test.tsx` for the page.

### `#9121` — A sign-up is paid into the organisation's account and confirmed only by Stripe (P1)

Given a connected account,
When a competitor pays for a sign-up,
Then the Checkout Session is created on the competition location's account (or the central one) with `orgSlug`, `locationId` and `bjjeireKind` on the session and its payment, an application fee only above 0, and the sign-up is confirmed only by an event the tenant fetched from Stripe by id on that account. A redelivered event applies once; a forged or unknown event, or an event for another organisation's account, confirms nothing.

**Owns**: T2 `registration/ConnectedSignUpIT` (`#9121` cases) with `organisation/ConnectEventIT` (signature, served event, unknown account, fetch failure, forwarded token); T1 `common/PlatformFeeTest` (rounding) and `registration/StripePaymentGatewayTest` (session metadata, fee only when set).

### `#9051` — An order is paid into the organisation's account (P1)

Given a shopper,
When they pay for an order,
Then the payment is taken on the selling location's account (or the central one), stock falls once Stripe confirms, and the order is listed in the admin with the account it was paid into and counted on the dashboard.

**Owns**: T2 `order/ConnectedOrderIT.shouldPayTheOrderIntoTheOrganisationsAccountAndCountItOnceStripeConfirms`; T1 `order/StripeShopPaymentGatewayTest` (metadata, fee).

### `#9122` — A refund comes from the account that took the payment (P1)

Given a paid sign-up or order,
When staff with the right role refund it,
Then the refund is created on the account stored with the payment, carrying `orgSlug` and `locationId`, whatever the payment mode is now. A payment taken before any account was connected is refunded from the platform account. The application fee follows Stripe's default for the account (it is not returned; ADR-0025 records the decision to return it before a rate above 0%).

**Owns**: T2 `registration/ConnectedSignUpIT` and `order/ConnectedOrderIT` (`#9122` cases); T1 refund metadata in both gateway tests.

### `#9123` — A location with no connected account sells nothing (P1)

Given an organisation paying per location,
When a location has no connected account,
Then a sign-up or an order there is refused with 409 `urn:bjjeire:payment-account-missing` before a place or stock is held and before Stripe is called, and the payments settings mark that location as unable to sell.

**Owns**: T2 `registration/ConnectedSignUpIT`, `order/ConnectedOrderIT` and `organisation/PaymentSettingsIT` (`#9123` cases); T4 the warning on the payments page.

### `#9124` — Sales figures follow the role and location (P1)

Given an owner, a location manager and a coach,
When each opens the sales figures,
Then the owner sees every account's figures, the manager only their locations', and the coach and front desk none (`reason` `role`). For owner and manager, the admin sign-up and order data (API rows) name the account paid into and the fee taken.

**Owns**: T2 `staff/StaffScopeIT.shouldShowSalesFiguresByAccountToOwnerAndManagerOnly`.

### `#9125` — Switching mode needs confirmation and leaves taken payments alone (P1)

Given an organisation switching between a central account and accounts per location,
When the owner confirms the switch,
Then new sales go to the new accounts, payments already taken stay with (and are refunded from) the account that received them, and an unconfirmed switch is 400 and a stale version 409.

**Owns**: T2 `organisation/PaymentSettingsIT.shouldSwitchModeOnlyWhenTheOwnerConfirms` and `registration/ConnectedSignUpIT.shouldKeepTakenPaymentsWithTheirAccountAfterTheModeSwitches`; T4 the confirmation on the payments page.

## User Story 14: light and dark themes on a neutral palette

[ADR-0031](../../../docs/adr/0031-light-and-dark-themes-neutral-palette.md), superseding ADR-0011. Built on `feat/linear-theme-refresh`. One release: competition mode removed (`#9190`, `#9191`, `#9196`), palette, typeface and decoration changed (`#9192`–`#9195`), and the design gates pass (`#9197`). The 2026-12-12 design review added `#9198` and `#9199`.

### `#9190` — The theme control switches between light and dark only (P1)

Given a visitor on any page,
When they use the theme control,
Then the page goes light to dark and back, and no competition mode is offered or applied anywhere.

**Owns**: T3 `useTheme` unit test (the switch, and that the competition class is never set). T6 smoke: `theme.ui` in `bjjeire-tests`.

### `#9191` — The saved choice, the device default and the old competition choice (P1)

Given no saved choice, a saved light or dark choice, a saved competition choice, or an unknown saved value,
When the site opens,
Then it follows the device setting, the saved theme, dark (and saves dark), or the device setting, respectively.

**Owns**: T3 `useTheme` unit test (every saved value). T6 smoke: reload keeps light.

### `#9192` — Neutral palette with one indigo accent (P1)

Given either theme,
When any page renders,
Then neutrals and the indigo accent come from the semantic theme tokens; status colours are distinct from the accent; no old-palette primitive (pine, oatmeal, brass, copper) or weave background remains, and there is no Support (Bitcoin donation) button.

**Owns**: T3 token-sheet unit test (no old-palette primitive or weave, accent and status tokens defined in both themes and different from each other) and the navigation unit test (no Support button). Design gates for hardcoded values run as a check, not as this issue's owner.

### `#9193` — Self-hosted Inter, monospace kept (P2)

Given any page,
When it renders,
Then the heading and body font tokens name Inter, the mono token keeps the monospace face, and every font file comes from the site's own origin.

**Owns**: T3 token-sheet unit test (font tokens). T6: no font request leaves the site's origin.

### `#9194` — WCAG 2.1 AA contrast and no axe violations in both themes (P1)

Given the light and the dark theme,
When the text, control and focus colour pairs are measured and the key pages are audited,
Then text pairs reach 4.5:1, large text and control pairs 3:1, focus is visible, and axe reports no violations.

**Owns**: T3 token contrast unit test (every semantic text, control and focus pair in both themes). T6 axe sweep in light and dark (`accessibility.md`).

### `#9195` — Every page reads correctly in both themes and at phone width (P2)

Given either theme,
When a visitor opens public, account and admin pages, down to 320px,
Then no surface keeps the other theme's colours, and opening a page never changes the theme.

**Owns**: T6 (theme kept across navigation; one public, one account and one admin page in each theme). Visual review: QA and the design critic; there are no screenshot baselines (testing strategy).

### `#9196` — The theme control says what it switches to (P2)

Given the theme control,
When a keyboard or screen-reader user reaches it,
Then its accessible name is "Switch to dark mode" or "Switch to light mode", it works from the keyboard, and on the narrowest phones it is in the menu.

**Owns**: T3 navigation theme control unit test (name follows the theme). T6 smoke: the header section reads the name.

### `#9197` — The ux-ui-agent-skills design gates pass on the SPA (P1)

Given the finished change,
When `lint_hardcodes` and `check_no_emoji` run on `src/bjjeire-app/src`, `validate_theme_refs` runs with `index.css` as the theme, and `validate_tokens` and `validate_contrast` run on `src/bjjeire-app/tokens/`,
Then each exits 0, run through the plugin's `scripts/gate.mjs` so each pass leaves a receipt for the files as they were measured.

**Owns**: the five gates (no test tier; the testing strategy has no design-lint layer). The build quotes each gate's output and receipt. `#9192` and `#9194` keep their own tests; the gates do not replace them.

### `#9198` — No organisation's identity in the default images (P2)

Given an organisation with no images of its own,
When a visitor opens Competitions or Shop, or a link to the site is shared,
Then competition cards show the organisation's logo when set and otherwise a neutral placeholder, product cards without a photo show a neutral placeholder, both decorative; the default favicon and share image are neutral files the site serves.

**Owns**: T4 `competitions-page-featured.integration.test.tsx` and `competitions-page.integration.test.tsx` (card header with and without a logo); T3 `card-media` unit test (placeholder decorative, logo shown); T3 `public-assets` unit test (every asset `index.html` and the manifest name exists; no organisation's file is built in).

### `#9199` — The design review's fixes (P3)

Given the design review of 2026-12-12,
When a visitor uses the site,
Then the page's main action leads, Competitions and Shop show four cards a row on a laptop and wider, list headers have one title and description, back links are one component, a division group names a shared age once, the footer is left aligned, account titles precede the tabs, the basket is in the phone header, and a finished competition does not scroll sideways on a phone.

**Owns**: T3 `list-page-header`, `back-link` and `division-groups` unit tests, the navigation unit test (basket in the bar); T5 `navigation-basket.browser.test.tsx` (the bar still fits at 320px) and `competition-leaderboard.browser.test.tsx` (the ranking tables scroll inside themselves). Visual review: the design critic and QA; there are no screenshot baselines.

### `#9200` — The owner sees every Gym and Insights feature (P1)

Given an owner,
When they open `/admin/features`,
Then every Gym and Insights feature is listed with a one-line description, whether the plan includes it, whether it is on, and which features it needs. The page opens while Competitions and Merch are off.

**Owns**: T6 (`bjjeire-tests/specs/features/platform.md`, planned). The page is proved by T4 `pages/__tests__/admin-features-page.integration.test.tsx`. The list document is proved by T2 `feature/FeatureAdminIT.shouldListEveryFeatureWithItsPlanScopeAndNeeds`.

### `#9201` — Essentials keeps the simple gym (P1)

Given an owner applies Essentials,
When they confirm the change list,
Then Gym, Attendance, Belt tracking and the Dashboard are on, and every other stored Gym or Insights feature that was on is turned off. A dry run returns that list and writes nothing.

**Owns**: T6 (planned). Preset membership is proved by T1 `feature/FeaturePresetsTest` (`#9201`). The dry run is T2 `FeatureAdminIT.shouldPreviewEssentialsWithoutWriting`. The change list before confirm is T4 `admin-features-page.integration.test.tsx`. Staff menus for those features arrive with later slices.

### `#9202` — A feature the plan does not include stays off (P1)

Given a feature the plan does not include,
When the owner tries to switch it on,
Then the answer is 409 `urn:bjjeire:feature-not-entitled` with "{Feature} is not included in this organisation's plan.", and nothing changes. This slice does not name a sellable plan.

**Owns**: T6 (planned). The refusal is proved by T2 `FeatureAdminIT.shouldRefuseAFeatureThePlanDoesNotInclude`.

### `#9203` — A feature names what it needs (P1)

Given Booking is switched on while the timetable is off,
When the owner saves,
Then the answer is 409 `urn:bjjeire:feature-needs` and the missing list names Timetable. The page offers to switch Gym on as well, as its own write, and then retries Booking.

**Owns**: T6 (planned). The problem is proved by T2 `FeatureAdminIT.shouldNameTheFeatureANewOneNeeds`. The offer is T4 `admin-features-page.integration.test.tsx`.

### `#9204` — Switching off names the impact and deletes nothing (P1)

Given a contributor reports live work for a feature,
When the owner switches it off,
Then the answer is 409 `urn:bjjeire:feature-off-impact` with that impact. Confirming with `confirmImpact: true` turns the feature off and deletes nothing.

**Owns**: T6 (planned). The refusal and the confirmed write are proved by T2 `feature/FeatureOffImpactIT`. A future booking is the acceptance journey and arrives with booking (slice S7). The page shows the impact strings the API returns.

### `#9205` — Only the owner switches features (P1)

Given a manager, coach or front-desk login, or an operator under support access,
When they open `/api/v1/feature/admin` or `/admin/features`,
Then the call is 403 `urn:bjjeire:forbidden` and the features tab is not in their menu.

**Owns**: T6 (planned). The refusal is proved by T2 `FeatureAdminIT.shouldRefuseAnyoneWhoIsNotTheOwner`. The menu is T4 `admin-features-page.integration.test.tsx`. The operator is T2 `StaffManagementIT.shouldRefuseAnOperatorTheFeatureSwitches` and T4 `admin-roles.integration.test.tsx`.

### `#9206` — A feature can be on at one location (P1)

Given Booking is on only at one open location,
When a caller reads `GET /api/v1/featureflag/locations`,
Then Booking is true only at that location. A guard on a record at a location where the feature is off answers 404.

**Owns**: T6 (planned). The locations document and the guard are proved by T2 `feature/FeatureLocationIT`. The pure "is this on at this location" helper is T3 `features/feature-flags/__tests__/feature-at-location.unit.test.ts`. Booking pages arrive in slice S7, so the acceptance journey that books a class waits.
