# Research: Tenant-Ready App

**Spec**: [spec.md](spec.md) · **Plan**: [plan.md](plan.md) · **Umbrella**: [../005-bjj-gym-platform/research.md](../005-bjj-gym-platform/research.md) · **Decisions**: ADR-0021 to ADR-0026

Every unknown was settled by reading the code (`src/bjjeire-api` at Spring Boot 4.2.0 with the OAuth2 resource server, OpenTelemetry and Micrometer; `src/bjjeire-app`) and the accepted ADRs. Items marked **Verify in build** depend on a vendor's current behaviour and are checked by the first task that touches them.

## R1. Delivery in slices

- **Decision**: 007 ships as six slices, each its own pull request built with `/build-feature`, in this order. Each leaves `main` releasable.
  1. **Rename** (Story 7): `bjjeirecompetition` → `competition`, routes, DTOs, the `Competitions` flag. Mechanical and breaking (`feat!:`), so it goes first while nothing else moves.
  2. **Runtime config and branding** (Story 5).
  3. **Correct on several copies** (Story 6): scheduler locks, cache rules, tenant observability.
  4. **Organisation and locations, and the data move** (Story 2, Story 4 data half).
  5. **Staff issuer and roles** (Story 1, Story 4 owner half).
  6. **Payments on the organisation's own account** (Story 3).
- **Rationale**: the stories touch disjoint code until slice 4, and each slice has its own acceptance proof. Slices 5 and 6 need the `Location` of slice 4. The rename first keeps later diffs readable.
- **Alternatives considered**: one pull request (too large to review: an estimated 150+ files); renaming last (every later slice would touch names twice).

## R2. The rename (Story 7, FR-028, FR-029)

- **Decision**:
  - Java package `bjjeirecompetition` → `competition`; classes drop the `BjjEire` prefix (`BjjEireCompetition` → `Competition`, `BjjEireCompetitionDto` → `CompetitionDto`, and so on). `registration` keeps its name.
  - Route `ApiRoutes.BJJEIRE_COMPETITION` (`/api/v1/bjjeire-competition`) → `ApiRoutes.COMPETITION` (`/api/v1/competition`, freed by spec 006 T055). The old route is removed in the same release (clarified Q2), not aliased.
  - Feature flag `BjjEireCompetitions` → `Competitions` (API enum, `application.yml` `FEATURE_COMPETITIONS`, SPA definitions, gitops and deploy values).
  - **Stored names do not change.** The collections stay `BjjEireCompetition` and `BjjEireCompetitionRegistration`, mapped with `@Document("BjjEireCompetition")`, because the collection `Competition` still holds the archived directory data until the operator drops it (spec 006 T056). A later record renames the collections after the drop.
  - SPA folders `features/bjjeire-competitions` and `features/bjjeire-competition-admin` → `features/competitions` and `features/competition-admin`. **Test id values stay** (`bjjeire-tests` selects by them); their constant names change.
- **Rationale**: one name for the module every organisation hosts (umbrella R11). The OpenAPI schema names change, which is a contract break recorded as intended (ADR-0002); the published `bjj-platform-openapi-contract:latest` is the baseline.
- **Alternatives considered**: keeping the old route as an alias (the constitution forbids a second name); renaming collections now (collides with the archived `Competition`).

## R3. Runtime config and branding (Story 5, ADR-0026)

- **Decision**:
  - Caddy serves `GET /config.json` from a template rendered at container start from environment variables on the HelmRelease (`APP_*`): API URL, app URL, staff issuer, athlete client id, authority and scope, organisation name, logo URL, favicon URL, currency, contact email, social links, the Cloudflare beacon token, local sign-in.
  - `main.tsx` fetches `/config.json` before rendering, alongside today's feature-flag load. `config/env.ts` keeps its Zod schema; it validates the fetched object, and falls back to `import.meta.env` only when `/config.json` is absent (Vite dev server, tests). An invalid config shows a full-page error and does not render the app (FR-024).
  - Copy in `config/content/` uses `{orgName}` placeholders, filled from config. `index.html` keeps neutral defaults; the document title and meta tags are set at runtime.
  - `bjjeire.organisation.*` properties give the API the name, sender name and public URL for mails and Stripe return URLs (FR-024a). The API refuses to start without them outside the `local` profile.
- **Rationale**: one frontend digest for every organisation (ADR-0004); names are placeholders until the new brand is chosen (clarified Q2).
- **Alternatives considered**: injecting into `index.html` (mixes config into the cached shell); build args per organisation (ADR-0026 rejects it).

## R4. Scheduled work exactly once (Story 6, FR-025)

- **Decision**: ShedLock (`shedlock-spring` and `shedlock-provider-mongo`, a new dependency) with a `shedLock` collection. Every `@Scheduled` method gets `@SchedulerLock` with `lockAtMostFor` above its worst-case run time: `HoldSweep`, `OrderHoldSweep`, `FinancialRecordsSweep`, `AccountInactivitySweep` and `EventPublicationSweep`. A T1 test fails if any `@Scheduled` method lacks `@SchedulerLock`.
- **Rationale**: the five sweeps run on every replica today (umbrella R0 finding 4). They are idempotent, but mail and Stripe calls should not repeat. The Mongo provider needs no new infrastructure.
- **Alternatives considered**: a Kubernetes CronJob per sweep (moves logic out of the app and its tests); leader election (more code, the old `deactivation` lock was removed with the directory).

## R5. Cache rules (Story 6, FR-026)

- **Decision**: `ApiCache` stays for public reads only: the upcoming competitions list, a published competition page, results and leaderboards, academy suggestions and the merch catalogue. Private and live reads (sign-ups, orders, stock held, accounts) never call `getOrCreate`; they may still call `removeByTag` to evict public entries. A T1 test lists the classes allowed to call `getOrCreate` and fails on any other caller.
- **Rationale**: the current callers are already public reads, so this mostly locks the rule in place before memberships and live results arrive.
- **Verify in build**: confirm `RegistrationSupport`, `RegistrationServiceImpl` and `StockLedger` only evict.

## R6. Tenant observability (Story 6, FR-027)

- **Decision**: a `bjjeire.tenant` property (the organisation slug, from the environment; `bjjeire` for now) becomes:
  - the OpenTelemetry resource attribute `bjjeire.tenant` (`otel.resource.attributes`);
  - a `tenant` field on every structured log line;
  - a common Micrometer tag `tenant` on every metric.

  Gitops adds the Grafana `tenant` variable and the per-tenant alert routing (a sibling-repo follow-up).
- **Rationale**: umbrella R14. With one organisation it changes nothing visible; with many it is the only way to see one organisation's health.

## R7. Organisation and locations (Story 2, FR-007 to FR-010)

- **Decision**:
  - A new `organisation` feature package holding `OrganisationSettings` (one document) and `Location` (one per gym), their admin routes and a `LocationGuard` used by other packages.
  - Dates are already stored as UTC `Instant`s or `LocalDate`s; competition days become `LocalDate` plus the location's `ZoneId`, replacing today's fixed `Europe/Dublin` (`common.DublinTime` callers move to the location's zone).
  - Every location-owned document gets `locationId`: `Competition` (hosting location), its sign-ups (copied at sign-up), `Product` (the selling location) and `MerchOrder` (copied from its products; one location per order, enforced at checkout).
  - Closing a location is refused while it has a competition still to come (FR-009) or unsent paid orders.
- **Rationale**: umbrella R6 and ADR-0024; `locationId` on every record is what role scoping and per-location payments both key on.
- **Alternatives considered**: products owned by the organisation with no location (breaks per-location payment for merch).

## R8. Moving BJJ Éire's data (Story 4, FR-018 to FR-021)

- **Decision**: an idempotent start-up migration in `MongoIndexInitializer`'s pattern (as spec 006's academy rekey):
  1. create `OrganisationSettings` and one `Location` (Ireland, `Europe/Dublin`, EUR) from `bjjeire.organisation.*` and `bjjeire.bootstrap.location.*` if absent;
  2. set `locationId` on every competition, sign-up, product and order that lacks it;
  3. create the first owner's invitation from `bjjeire.bootstrap.owner-email` if no owner exists.

  It logs counts before and after; a second run changes nothing. Athlete accounts need no change: they stay keyed by issuer and subject, and the athlete issuer is today's account issuer (ADR-0023).
- **Rationale**: nothing is live, so a start-up migration on the test dataset proves SC-003; production runs the same code when an environment exists.
- **Alternatives considered**: a one-off script (untested in CI); the seeder (only knows the test dataset).

## R9. The staff issuer (Story 1, FR-001 to FR-006, ADR-0024)

- **Decision**:
  - **Package**: a new `staff` feature package: `StaffLogin`, `StaffCredential` (a passkey), `StaffSession` (a refresh token), `StaffInvitation`, `SupportGrant`, the sign-in routes and the token service.
  - **Passkeys**: Spring Security's WebAuthn support (`spring-security-webauthn`, built on WebAuthn4J) for the registration and authentication ceremonies, with Mongo-backed implementations of its credential and user-entity repositories. The relying party id is the organisation's host. **Verify in build**: the API is a stateless resource server, so the ceremony endpoints keep their challenge in a short-lived `StaffCeremony` document instead of the HTTP session.
  - **One-time links**: a 256-bit random token, stored hashed, single use, valid 15 minutes, mailed through the existing `Mailer`. Used for the first sign-in (to register a passkey) and as the fallback.
  - **Tokens**: `NimbusJwtEncoder` signs 15-minute access tokens (ES256) with the organisation's key (from Key Vault in clusters, a local key under the `local` profile). Claims: `sub` (staff login id), `role`, `loc` (location ids, or `*` for owners), `sv` (the login's version). A rotating refresh token sits in an `HttpOnly`, `Secure`, `SameSite=Strict` cookie scoped to `/api/v1/staff/session`; reuse of a rotated token revokes the session.
  - **Within one minute** (FR-005): `sv` increments on every role, location or removal change. A filter compares the token's `sv` with the login's current version, read through a per-replica cache that expires after 30 seconds, so a change takes effect within a minute without shortening tokens.
  - **Routing**: `RoutingJwtDecoder` gains the staff issuer (the organisation's own URL). `IssuerAwareAuthoritiesConverter` maps a staff token to `ROLE_STAFF` plus `STAFF_<ROLE>`; athlete tokens still get only `ROLE_ACCOUNT`. `SecurityConfig` maps each admin route family to the roles of FR-001a; services call `LocationGuard` for location scope.
  - **Personal details** (FR-001b): admin DTOs that carry email, phone, date of birth or address are built through one `StaffView` mapper that blanks those fields for coach and front desk (front desk keeps an order's delivery name and address). Since 2026-12-30 the profile's gender and belt, every amount, the platform fee and the Stripe account are blanked too. CSV exports use the same mapper.
  - **Support grants**: `SupportGrant` (operator email, granted by, starts, ends at most 8 hours later, ended early). In 007 an owner issues one-time support links; an operator signs in with a support token that carries `grant` and the owner's view with `STAFF_SUPPORT`. Every request under it is written to the audit log with the grant id. When the control plane arrives (008), it requests grants instead of the owner emailing a link.
  - **Entra**: until slice 5 ships, the organiser keeps signing in through the Entra workforce tenant (and local sign-in in development). From slice 5 the tenant API stops accepting workforce tokens: staff use the staff issuer, operators use support grants, and today's local organiser sign-in becomes the staff issuer's development mode (ADR-0014's scope, superseded by ADR-0024).
- **Rationale**: ADR-0024; Spring Security already in use; no stored passwords.
- **Alternatives considered**: Spring Authorization Server (a full OAuth server is more than one issuer for one SPA needs); Keycloak (ADR-0024 rejected it).
- **Verify in build**: the exact Spring Security 7 WebAuthn API for non-session use; the `NimbusJwtEncoder` key source for Key Vault.

## R10. Payments on the organisation's own account (Story 3, ADR-0025)

- **Decision**:
  - **Connecting**: Stripe Connect, accounts equal to Standard. The owner starts onboarding from the payments settings page; the API creates the connected account and an Account Link, and stores the account id on `OrganisationSettings` (central mode) or on each `Location` (per-location mode) once Stripe reports `charges_enabled`.
  - **Verified in build (T108, 2026-12-12)**: Stripe's docs now describe account *types* as legacy for new integrations and steer them to controller properties ([accounts](https://docs.stripe.com/connect/accounts), [migrate to controller properties](https://docs.stripe.com/connect/migrate-to-controller-properties)). The build creates v1 Accounts with the controller properties that equal a Standard account: `stripe_dashboard.type=full`, `fees.payer=account`, `losses.payments=stripe`, `requirement_collection=stripe`; onboarding is a v1 Account Link (`account_onboarding`). No OAuth: the platform creates the account rather than linking one the owner already has, so there is no OAuth client to run. Accounts v2 was not used: stripe-java 34.2.0's v1 surface covers it and the stored shape (one account id per payee, plus a pending id while onboarding) would not change. The account is created with an idempotency key per payee, so a double click opens the same account.
  - **Amended (2026-12-30, #437)**: Stripe now refuses `POST /v1/accounts` to platforms that signed up for Connect recently. Accounts are created with `POST /v2/core/accounts`: `dashboard=full`, `fees_collector` and `losses_collector` both `stripe`, and the `merchant` configuration with `card_payments`. The Account Link, the `charges_enabled` read and `account.updated` stay on v1, which [accepts and reports v2 accounts](https://docs.stripe.com/connect/accounts-v2/account-creation).
  - **Fee on refunds**: refunds do not set `refund_application_fee`, Stripe's default, so the platform keeps the fee on a refunded payment. At 0% nothing changes. **Decided by the owner, 2026-12-30:** a refund returns the platform fee in proportion to the amount refunded. Not built: refunds must set `refund_application_fee` before a rate above 0% is set.
  - **Direct charges**: both gateways (`registration.StripePaymentGateway`, `order.StripeShopPaymentGateway`) create Checkout Sessions with `RequestOptions.setStripeAccount(payee)` and `payment_intent_data.application_fee_amount` when the fee is above zero (the fee is omitted at 0%). Refunds are created on the same account; whether the application fee is refunded follows Stripe's rules for that account.
  - **Fee**: one rule for every organisation (FR-011a): `bjj-platform.payments.fee-basis-points` (`BJJPLATFORM_PAYMENTS_FEEBASISPOINTS`), default `0`, rounded half-up to whole cents and never above the amount, set by the operator in the environment's values, never per organisation in code. Each payment stores `stripeAccount` and `applicationFeeCents`.
  - **Metadata**: `bjjeireKind`, `orgSlug` and `locationId` on every session, payment intent and refund.
  - **Events (interim until 008)**: ADR-0025 routes Connect events through the control plane, which does not exist until sub-record 008. In 007 the tenant API hosts the platform's Connect webhook itself (one organisation means one destination): it checks the signature, then **fetches the event from Stripe by id** with the `Stripe-Account` header and processes it through the existing `StripeEvent` and `OrderStripeEvent` stores. The processing is written behind `POST /internal/v1/stripe-events` (event id in, fetch, process), so 008 only moves the signature check and the forward to the control plane and removes the secret from the tenant. Recorded in Complexity Tracking.
  - **Old payments**: a payment with no `stripeAccount` was taken on the platform's own account; its refund is made there.
- **Rationale**: FR-011 to FR-017; ADR-0013's rule (only a confirmed Stripe event confirms) holds, because the tenant re-reads every event from Stripe.
- **Alternatives considered**: building the control plane's Connect router in 007 (pulls 008's deployable, namespace and mesh policy forward); destination charges (ADR-0025 rejected them).

## R11. Testing approach

- **Failing tests first**, by slice, each tagged with its issue (`@Tag("#91NN")`, Vitest titles):
  - **T1**: the scheduler-lock and cache-caller guards; role table (FR-001a) as a table-driven `SecurityConfig` test; `StaffView` blanking; fee arithmetic.
  - **T2 (`*IT`)**: staff invitation, one-time link, passkey ceremonies (with WebAuthn4J's test authenticator), token issue, refresh rotation and reuse detection, `sv` revocation within a minute (with the fixed clock), every admin route against every role and location (a generated matrix: `#9102`, `#9103`, `#9107`), last-owner rule, support grants and their audit, location CRUD and closing rules, the data move with counts (`#9130`), Connect direct charges against `RecordingPaymentGateway` (extended for `stripeAccount` and fee), the internal event route fetching by id, two app instances racing a sweep (`#9150`).
  - **T3/T4**: runtime config loading and its error page; `{orgName}` copy; the staff sign-in pages; staff, locations and payments settings pages; role-aware admin navigation.
  - **T0**: OpenAPI break for the rename recorded; Pact interactions for the new staff and settings routes.
  - **T6**: the `bjjeire-tests` scenarios listed in the spec's Acceptance Coverage.
- **Rationale**: constitution IV; the role and location matrix is the highest-risk rule, so it is generated rather than hand-listed.

## R12. Requirement ids

- **Decision**: 007 uses `#9101` onward (and the umbrella's `#9050`, `#9051`). Spec 006's `#9006`–`#9016` overlap the umbrella's Story 2 reservations (`#9010`–`#9015`); those umbrella ids move to a free block when 008 is specified. `specs/stc/README.md` records the platform ranges in this record's slice 1.
