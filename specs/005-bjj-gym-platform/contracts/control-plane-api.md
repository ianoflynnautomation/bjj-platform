# Contract: Control plane API (planned)

Planned surface of `bjjeire-platform` (R1). None of it exists yet. Each sub-record that builds a route moves it into `specs/stc/platform/contract.yaml` and the published OpenAPI artifact (`bjjeire-platform-openapi-contract`). Errors are `ProblemDetail` (`urn:bjjeire-platform`). Lists use `PagedResponse<T>`.

## Write kinds

| Kind | Authentication |
|---|---|
| Public | None |
| Prospective owner | None until payment. A Stripe Checkout session binds the sign-up |
| Operator | Entra workforce JWT, app role `Platform.Operator` |
| Tenant service | A service token per tenant (a JWT signed by the control plane, `sub=org:<slug>`, audience `bjjeire-platform`), presented from the tenant namespace. Mesh mTLS is also required |
| Stripe | Signature of the platform's webhook secrets |

## Public and sign-up (008)

| Method & path | Kind | Purpose | Spec |
|---|---|---|---|
| `GET /platform/v1/plans` | Public | Plans with modules and monthly price | #9010 |
| `GET /platform/v1/slugs/{slug}/availability` | Public | `{ available: bool, reason? }` | #9013 |
| `POST /platform/v1/signups` | Prospective owner | `{ orgName, slug, region: eu\|us, planId, ownerEmail, ownerName }` → `{ signupId, checkoutUrl }`. Reserves the slug for 30 minutes | #9011, #9013, #9015 |
| `GET /platform/v1/signups/{signupId}` | Public (unguessable id) | Progress: `{ state, steps[], orgUrl? }` | #9012 |
| `POST /platform/v1/stripe/billing-webhook` | Stripe | Platform subscription events: start provisioning when checkout completes, `past_due`, and paid | FR-018 |

## Catalogue (008)

| Method & path | Kind | Purpose | Spec |
|---|---|---|---|
| `GET /platform/v1/catalogue/competitions?from&to&country&org&page&pageSize` | Public | Upcoming published competitions from all organisations, ordered by `startDate`. Edge cache 60 s | #9031 |
| `PUT /platform/v1/catalogue/competitions/{competitionId}` | Tenant service | Upsert a `CompetitionListing` for the calling organisation. Idempotent | FR-031 |
| `DELETE /platform/v1/catalogue/competitions/{competitionId}` | Tenant service | Remove the listing | FR-031 |

## Athlete index (008; read by 011)

| Method & path | Kind | Purpose |
|---|---|---|
| `PUT /platform/v1/athletes/{athleteOid}/organisations` | Tenant service | Body `{ kinds: [member\|competitor\|buyer] }`. Upsert the link for the caller |
| `GET /platform/v1/me/organisations` | Athlete JWT | `[{ slug, name, region, url, kinds }]`. The athlete hub then calls each tenant directly |

## Stripe Connect (007/008)

| Method & path | Kind | Purpose |
|---|---|---|
| `POST /platform/v1/stripe/connect-webhook` | Stripe | Verify, look up `event.account` in `ConnectedAccountRoute`, enqueue a `StripeEventForward`. Always answers 2xx once stored |
| `POST /platform/v1/connect/onboarding-links` | Tenant service | `{ locationId? }` → a Stripe OAuth or Account Link URL. The route is recorded when it completes |

## Operator console (008)

| Method & path | Kind | Purpose | Spec |
|---|---|---|---|
| `GET /platform/v1/operator/organisations?state&region&page` | Operator | Plan, state, region, sign-up date, last payment, health | #9020, #9024 |
| `PATCH /platform/v1/operator/organisations/{slug}` | Operator | `{ planId?, ring?, pinUntil?, graceDays? }` | #9021 |
| `POST /platform/v1/operator/organisations/{slug}/suspend` | Operator | Requires `confirmLiveCompetition: true` when one is within its sign-up window or on the day | #9022 |
| `POST /platform/v1/operator/organisations/{slug}/resume` | Operator | | |
| `POST /platform/v1/operator/organisations/{slug}/close` | Operator, or tenant service (owner-initiated) | Starts `closing` | #9023 |
| `POST /platform/v1/operator/organisations/{slug}/break-glass` | Operator | A time-boxed support grant. Audited | R5 |
| `GET /platform/v1/operator/provisioning-runs?slug` | Operator | | #9012 |
| `GET /platform/v1/operator/ai-usage?month&region` | Operator | AI cost per organisation against its allowance. Pulled from each tenant's `GET /internal/v1/ai-usage` | FR-079, SC-015 |

## Control plane → tenant (internal, R7, R11, R13)

Served by the **tenant** API under `/internal/v1/*`. Istio `AuthorizationPolicy` lets only the `bjj-platform` service account reach it. It also needs a platform-signed JWT with audience `org:<slug>`.

| Method & path | Purpose |
|---|---|
| `POST /internal/v1/stripe-events` | `{ eventId, account }`. The tenant fetches the event from Stripe and processes it idempotently (dedupe on `StripeEvent`) |
| `GET /internal/v1/modules/{module}/live-data` | `{ blocking: bool, reasons[] }`. Downgrade guard |
| `POST /internal/v1/lifecycle` | `{ state: active\|suspended\|closing }`. Toggles read-only mode, member billing pause and the notice |
| `POST /internal/v1/export` | Starts a full data export to the tenant's Blob container. Returns `{ exportId }` |
