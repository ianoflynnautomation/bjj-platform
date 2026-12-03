---
description: "Task list for BJJ Éire Accounts and Order History"
---

# Tasks: BJJ Éire Accounts and Order History

**Input**: Design documents from `specs/004-accounts-order-history/`: [spec.md](spec.md), [plan.md](plan.md), [research.md](research.md), [data-model.md](data-model.md), [contracts/contract.yaml](contracts/contract.yaml), [quickstart.md](quickstart.md)

**Prerequisites**: spec.md, plan.md

Build with `/build-feature specs/004-accounts-order-history/spec.md`, one phase per pull request. Do not run `/speckit-implement`.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: User story id (US1, US2, …)
- Name the feature package or folder. Give an exact file path only when the path is itself a contract, and derive the rest from the code while building

## Path Conventions

- API: `src/bjjeire-api/src/main/java/com/bjjeire/api/<feature>/` (`account`, `order`, `registration`, `config`)
- SPA: `src/bjjeire-app/src/features/<feature>/` (`account`, `account-admin`, `merch`)
- Seeder: `seeder/data-test/<entity>/`
- Other repos, edited from this container but never applied or pushed from it:
  - `/workspaces/bjjeire-terraform-azurerm-aks`
  - `/workspaces/bjjeire-gitops`
  - `/workspaces/bjjeire-deploy`
  - `/workspaces/bjjeire-tests`

---

## Phase 1: Setup (governance, specs, prerequisites)

**Purpose**: Record the decisions and contracts before any route moves (constitution principle V gate, plan § Constitution Check).

- [x] T001 Write `docs/adr/0019-one-account-orders-read-through-it.md` from `docs/adr/0000-template.md`. It:
  - amends ADR-0012: account role, email-code-only sign-in, email claim trusted as verified (research R2, R3);
  - amends ADR-0016: optional account token on `POST /api/v1/order`; a present but invalid token answers 401 (R10);
  - supersedes ADR-0018: no order key or secret link; mails link to `/account/orders/{id}`; the return page uses the Stripe session id (R5);
  - records released orders and the never-re-link rule (R6), and the inactivity policy (R9).

  Mark ADR-0018 "Superseded by ADR-0019", add a line to `docs/adr/README.md`, and add the row to the `AGENTS.md` table: "Accounts, the `account` package, `ROLE_ACCOUNT`, released orders, `checkout-status`" → ADR-0019.
- [x] T002 Amend `.specify/memory/constitution.md` to **1.4.0**. Rewrite principle V's competitor and guest-order paragraphs:
  - account routes need `ROLE_ACCOUNT`, gated by `BjjEireCompetitions` OR `Merch`;
  - `POST /api/v1/order` takes no token or an account token;
  - `GET /api/v1/order/checkout-status` is public by Stripe session id;
  - organiser account routes need the writer authority.

  Add a dated amendment note with the migration line "nothing is live; no data moves".
- [x] T003 [P] Take the `#7001`–`#7034` range in the overlay: create `specs/stc/accounts/spec.md` with a **Requirements** line (new epic, provisional ids), one section per issue, each with its **Owns** line from spec § Acceptance Coverage. Create `specs/stc/accounts/traceability.md` (empty table) and `specs/stc/accounts/contract.yaml` (served surface only, empty until slice 1 ships).
- [x] T004 [P] Add the deliberate breaks to `contracts/openapi-accepted-breaks.txt`, each with "nothing is live; ADR-0019":
  - the `/api/v1/competitor/me*` → `/api/v1/account/me*` renames;
  - the removal of `GET /api/v1/order/{id}`, `POST /api/v1/order/{id}/checkout` and `X-Order-Key`;
  - the `POST /api/v1/local-sign-in/competitor` → `/account` rename.

  Follow the file's existing format.
- [ ] T005 [P] _(open: the tenant and its email-OTP flow, and the variable and secret renames, go in their own pull request in that repo; its tfvars cannot be read from here.)_ In `/workspaces/bjjeire-terraform-azurerm-aks`, plan the External ID tenant (research R2):
  - the account API registration (scope `access_as_account`) and the SPA registration;
  - one sign-up/sign-in user flow with **email one-time passcode** as the only method, through the `microsoft/msgraph` provider. If the provider cannot express the flow, add a runbook step that names the exact Graph call;
  - the `email` claim emitted in access tokens;
  - Key Vault secrets renamed from `bjj-api-competitor-*` to `bjj-api-account-*`, and `variables.tournament.tf` renamed to `variables.account.tf` with `account_tenant_id` and `account_api_audience`.

  Run `terraform fmt` and `validate` only. Never `apply`.
- [x] T006 [P] _(2026-11-29: nothing to rename. Neither repo references any competitor variable or Key Vault secret; the API reads its defaults there.)_ In `/workspaces/bjjeire-gitops` and `/workspaces/bjjeire-deploy`, rename the competitor env vars and values to their account names (`ACCOUNT_ISSUER_URI`, `ACCOUNT_AUDIENCE`, `ACCOUNT_SCOPE`, `ACCOUNT_DIRECTORY_*`) and the Key Vault secret references to match T005. Never edit `Chart.yaml` `version:` by hand. Do not push.

**Checkpoint**: the decisions are recorded, the range is taken, and the infra changes are ready for review in their repos.

---

## Phase 2: Foundational (rename `competitor` to `account`, behaviour unchanged)

**Purpose**: research R1. Every later story builds on the new names. This phase changes names only: every existing test is renamed and still passes, with no behaviour change. It blocks all stories.

### Tests first

- [x] T007 Rename the API tests in place, from the `competitor` test package to `account`: `CompetitorIntegrationTest`, the deletion and revocation ITs, `LocalSignInTokens` tests, the `SecurityConfig` competitor-access ITs and `SeederIT`'s competitor cases. Point them at `/api/v1/account/me`, `/api/v1/account/me/competitions`, `ROLE_ACCOUNT`, `Account`, `DeletedAccount` and `POST /api/v1/local-sign-in/account`. Run them and confirm they fail only because the names do not exist yet.
- [x] T008 [P] Rename the SPA tests:
  - `features/competitor/**/__tests__` move to `features/account/**/__tests__`;
  - `lib/__tests__/api-client-competitor.integration.test.ts` becomes `api-client-account.integration.test.ts`;
  - `contracts/pact/competitor.pact.test.ts` becomes `account.pact.test.ts`, with the new paths.

  Confirm they fail for the missing names only.

### Implementation

- [x] T009 Rename the API:
  - **Packages:**
    - package `competitor` → `account`;
    - `Competitor` → `Account` (`ENTITY_NAME = "Account"`) and `DeletedCompetitor` → `DeletedAccount` (`"DeletedAccount"`);
    - `CompetitorAccountDeleting` → `AccountDeleting(accountId)`;
    - `MongoRevokedCompetitors` → `MongoRevokedAccounts`, and `RevokedCompetitors` → `RevokedAccounts`;
    - `Eligibility` and `EligibleDivisionController` move to `registration`.
  - **Routes:** `ApiRoutes.COMPETITOR` → `ApiRoutes.ACCOUNT` (`/api/v1/account`), and `/me/history` → `/me/competitions`.
  - **Auth and config:**
    - `ROLE_COMPETITOR` → `ROLE_ACCOUNT` in `SecurityConfig`, `IssuerAwareAuthoritiesConverter` and `RoutingJwtDecoder`;
    - `bjjeire.competitor-auth` and `competitor-directory` → `bjjeire.account-auth` and `account-directory` in `BjjEireProperties` and `application.yml`, with the env vars of T006;
    - `LocalSignInTokens.COMPETITOR_ISSUER` → `ACCOUNT_ISSUER`, with route `/api/v1/local-sign-in/account`.
  - **Registrations:** `BjjEireCompetitionRegistration.competitorId` → `accountId`.
  - Register the renamed `@Document` types on `MongoIntegrationTest.resetPersistentState()`, and rename the indexes in `config/MongoIndexInitializer` (`ux_account_identity`). Makes T007 pass.
- [x] T010 [P] Rename the seed:
  - `seeder/data-test/competitors/` → `seeder/data-test/accounts/`, with `_template.json` updated;
  - registration seed files: `competitorId` → `accountId`;
  - `SeederCollection`.

  `specs/database-contracts/competitor.md` becomes `account.md`, with the same fields for now. Update the rename in `bjjeire-competition-registration.md` and in `.claude/rules/mongodb.md`'s collection list.
- [x] T011 [P] Rename the SPA:
  - `features/competitor` → `features/account`;
  - `lib/competitor-auth.ts` and `competitor-msal-config.ts` → `lib/account-auth.ts` and `account-msal-config.ts`;
  - in `lib/api-client.ts`, the account token goes on `account` and `registration` routes;
  - `API_ROUTES`;
  - `types/competitor.ts` → `types/account.ts`, with the `*.contract.ts` check;
  - `config/content` competitor copy → `account.ts`, keeping today's wording until US1;
  - test ids → `constants/accountDataTestIds.ts`, with the **values unchanged** until Phase 10 so `bjjeire-tests` keeps passing.

  `VITE_APP_*` competitor variables are renamed in `config/env.ts` and the Dockerfile and compose build arguments. Makes T008 pass.
- [x] T012 Add the fail-closed start check: outside the `local` profile, the API refuses to start when `bjjeire.account-auth.issuer-uri` is the all-zero placeholder and `BjjEireCompetitions` or `Merch` is on. It is tested in a `*Test` (research R2).
- [x] T013 Run `mvn clean verify`, then `npm run lint && npm run typecheck && npm test && npm run test:integration && npm run test:pact`. Every renamed test passes, with no behaviour change.

**Checkpoint**: same behaviour, new names. User stories can start.

---

## Phase 3: User Story 1 — One account for competitions and the shop (Priority: P1) 🎯 MVP

**Goal**: one account entry point while either flag is on. Details only at creation; competitor details at the first sign-up.

**Independent Test**: quickstart § 1.

### Tests first

- [x] T014 [P] [US1] API ITs (T2):
  - `#7001`: with `BjjEireCompetitions` and `Merch` both off, every `/api/v1/account/**` route answers 404 before authentication; with either on, `/api/v1/account/me` answers for an account token.
  - `#7003`: `PUT /api/v1/account/me` with only `firstName` and `lastName` saves an account with `competitorDetails: null`. Check the rules from `data-model.md`: `firstName` "Required on first save, ≤ 60, trimmed", and `lastName` the same.
  - `#7004`: `profileComplete` is false until the six fields under `competitorDetails` are present, and `eligible-division` answers as today for a complete account.
- [x] T015 [P] [US1] SPA tests:
  - `components/layout/__tests__/use-nav-items.unit.test.tsx` and `navigation.unit.test.tsx`: the account icon appears for each flag combination with `BjjEireCompetitions` or `Merch` on, and not with both off (`#7001`).
  - `__tests__/app-routes.integration.test.tsx`: `/account/*` redirects to the default page with both off (`#7001`).
  - `pages/__tests__/account-page.integration.test.tsx`: Details always; Sign-ups only with `BjjEireCompetitions`; Orders only with `Merch`; no visible "competitor account" copy (`#7002`).
  - `features/account/**/__tests__`: account creation asks for first and last name only (`#7003`).
  - `pages/__tests__/sign-up-page.integration.test.tsx`: with no competitor details, the sign-up opens the competitor-details step and returns to the division choice after saving (`#7004`).
- [ ] T016 [US1] _(scenarios listed in `bjjeire-tests/specs/features/accounts.md`; tests not written)_ List the T6 scenarios `#7001`–`#7004` for `/workspaces/bjjeire-tests/specs/features/accounts.md` (new file), in that file's wording, then implement them there (Phase 10).

### Implementation

- [x] T017 [US1] API, in the `account` package:
  - `CompetitorDetails` (embedded): `middleName`, `nationality` (ISO 3166-1 alpha-2), `dateOfBirth` (past), `gender`, `belt`, `academy`, `affiliation` (≤ 80), `phone` (≤ 30), `address`, with the existing validation moved unchanged;
  - `Account` keeps `firstName` and `lastName` as basic details;
  - `SaveAccountCommand` takes an optional `competitorDetails`;
  - `profileComplete` reads competitor details;
  - `registration`'s `SignUpProfile` reads them through `account`'s published lookup.

  Gate the account routes in `SecurityConfig` and the feature-path filter on `BjjEireCompetitions` OR `Merch` (research R10). Update `specs/database-contracts/account.md` and `seeder/data-test/accounts/_template.json`. Makes T014 pass.
- [x] T018 [US1] SPA:
  - **Gating:** the account routes in `config/features.ts` use `flag: ['BjjEireCompetitions', 'Merch']` (`FeatureFlagRequirement`, as `#6028`). The nav icon uses `isRequirementEnabled`.
  - **Pages:** `pages/AccountPage.tsx` gets tabs (Details, Sign-ups, Orders), each gated by its flag. The details form holds names only, and a separate competitor-details form is reused by the sign-up step.
  - **Copy:** the "competitor account" copy becomes "account" in `config/content/account.ts`.

  No new `memo`, `useMemo` or `useCallback`. Check all three themes. Makes T015 pass.
- [x] T019 [US1] Living specs:
  - create `specs/features/accounts.md` with US1 as built;
  - edit `specs/features/competitions.md` BE2: the account is no longer competitor-only, the profile is split, and `#5038` now means the account entry point needs either flag;
  - rows for `#7001`–`#7004` in `specs/stc/accounts/traceability.md`;
  - add the served routes to `specs/stc/accounts/contract.yaml`.

**Checkpoint**: quickstart § 1 passes, and this story can ship on its own.

---

## Phase 4: User Story 2 — Orders placed while signed in are kept in the account (Priority: P1)

**Goal**: signed-in orders record their account and are readable only there. The order key is gone.

**Independent Test**: quickstart § 2.

### Tests first

- [x] T020 [P] [US2] API ITs (T2), in the `order` test package, with the recording Stripe fake:
  - `#7006`/`#7007`: `POST /api/v1/order` with an account token stores `accountId` and the account's email, ignoring the body's email; with no token it stores no `accountId`; with an invalid token it answers 401 and creates nothing.
  - `#7008`: `GET /api/v1/account/orders` lists the account's orders newest first, with `canResumePayment` true only while the hold lasts; `POST /api/v1/account/orders/{id}/checkout` reopens the same Stripe session.
  - `#7009`: `GET /api/v1/account/orders/{id}` returns lines, delivery, amounts, status, tracking and refund.
  - `#7010`: another account's order, an unknown id and a guest order with a different email all answer the same 404 problem.
  - `#7011`: `GET /api/v1/order/checkout-status?session=` returns only `orderNumber` and `paymentState` (`AWAITING_PAYMENT`, `CONFIRMED`, `NOT_PAID`); an unknown session, or one created more than 24 h ago, answers 404.
  - Assert in `OrderIntegrationTest` that `GET /api/v1/order/{id}` and `X-Order-Key` no longer exist (FR-014).
- [x] T021 [P] [US2] API test (T2): every order mail (confirmed, dispatched, cancelled, refunded) links to `<site>/account/orders/{id}`, and none contains `#key=` (FR-015). Assert it in the existing order mail ITs.
- [x] T022 [P] [US2] SPA tests:
  - `pages/__tests__/checkout-page.integration.test.tsx`: signed in, the name and email are filled in and the email is read-only, and the order request carries the account token; signed out, there is no sign-in step (`#7006`, `#7011`).
  - `pages/__tests__/account-orders-page.integration.test.tsx` and `account-order-page.integration.test.tsx`: the list, details and "Return to payment" (`#7008`, `#7009`).
  - `pages/__tests__/checkout-complete-page.integration.test.tsx`: it shows the order number and payment state only, with "View your order" (`#7011`).
  - `pages/__tests__/basket-page.integration.test.tsx`: it resumes from the session-stored Stripe URL while the hold lasts.
  - Update `contracts/pact/` for the account order routes and checkout-status.
- [x] T023 [US2] List the T6 scenarios `#7006`, `#7008`, `#7009` and `#7011` for `bjjeire-tests/specs/features/accounts.md`. Use seeded orders (data-model § Test seed), so no Stripe payment is needed.

### Implementation

- [x] T024 [US2] API, in the `order` package:
  - **Order fields:** `MerchOrder.accountId` (ObjectId string or null) and `releasedAt` (instant or null). Remove `accessKey`, `OrderAccessKeys`, `X-Order-Key`, `GET /{id}` and the guest `POST /{id}/checkout`.
  - **New routes:** `AccountOrderController` at `/api/v1/account/orders` (list, get, resume) and the `checkout-status` route. Stripe's `success_url` becomes `/shop/checkout/complete?session_id={CHECKOUT_SESSION_ID}`.
  - **Indexes:** `ix_order_account_created` (`accountId`, `createdAt` desc, partial on `accountId` existing), in `config/MongoIndexInitializer`.
  - **Mails:** they link to `/account/orders/{id}`.
  - **Security:** in `SecurityConfig`, `POST /api/v1/order` takes an optional account token, and a present but invalid one answers 401. `/api/v1/account/orders/**` needs `Merch`.
  - **Docs:** update `specs/database-contracts/merch-order.md`.

  Makes T020 and T021 pass.
- [x] T025 [US2] _(the shopper account in slice 1; its owned order in `seeder/data-test/orders/` with slice 2, both checked in `SeederIT`)_ Seed `shopper@acceptance.bjjeire.test` (no competitor details) in `seeder/data-test/accounts/`, with one owned order in `seeder/data-test/orders/`: a new test-only collection directory with `_template.json`, never pruned, like registrations. Extend `SeederIT`.
- [x] T026 [US2] SPA:
  - **Checkout:** prefill and send the token from `features/merch`.
  - **Pages:** `pages/AccountOrdersPage.tsx` and `AccountOrderPage.tsx` (reuse the order-details component), and `pages/CheckoutCompletePage.tsx`.
  - **Basket:** resume from session storage.
  - **Removed:** `pages/OrderPage.tsx` and the `/shop/orders/:id` path.
  - **Copy and ids:** in `config/content/merch.ts` and `account.ts`, and the test-id constants.

  Makes T022 pass.
- [x] T027 [US2] Living specs:
  - edit `specs/features/shop.md`: FR-015, FR-016 and `#6011` are replaced; mark `#6011` withdrawn with a note, keeping its id;
  - update `specs/stc/shop/spec.md`, `contract.yaml` and `traceability.md` for the removed routes;
  - in `specs/features/accounts.md`, add US2 and its traceability rows.

**Checkpoint**: quickstart § 2 passes. No route or mail reads an order by key.

---

## Phase 5: User Story 3 — Past guest orders appear once the shopper signs in with that email (Priority: P1)

**Goal**: guest orders link at read time by verified email.

**Independent Test**: quickstart § 3.

### Tests first

- [x] T028 [P] [US3] API ITs (T2):
  - `#7012`: guest orders under the account's email, placed before the account existed, are listed.
  - `#7013`: a token without an `email` claim gives `email: null` and `emailVerified: false`, and lists owned orders only.
  - `#7014`: `NEW.Person@example.ie ` matches `new.person@example.ie`; `newperson@…` and `new.person+x@…` do not.
  - `#7015`: after the account's email changes, owned orders stay, old-email guest orders go and new-email guest orders appear.
  - Each case also checks `GET /api/v1/account/orders/{id}` agrees with the list.
- [x] T029 [P] [US3] SPA test: `pages/__tests__/account-orders-page.integration.test.tsx` shows the unverified-email notice when `emailVerified` is false (`#7013`).
- [x] T030 [US3] List the T6 scenario `#7012` for `bjjeire-tests/specs/features/accounts.md`, using the seeded guest order under `shopper@…`.

### Implementation

- [x] T031 [US3] API, in the `order` package:
  - the linked-orders rule from data-model § "Linked orders";
  - `ix_order_guest_email_created` (`email`, `createdAt` desc). As built: not partial, because a MongoDB partial filter cannot express "field absent";
  - `account` refreshes `email` from the token claim (lower-cased and trimmed) on each sign-in touch, and exposes `emailVerified`.

  Seed one guest order under `shopper@…` in `seeder/data-test/orders/`. Makes T028 pass.
- [x] T032 [US3] SPA: the unverified-email notice, with copy in `config/content/account.ts`. Makes T029 pass.
- [x] T033 [US3] Living specs: `specs/features/accounts.md` US3, traceability rows `#7012`–`#7015`, and the `account.md` and `merch-order.md` contract updates.

**Checkpoint**: quickstart § 3 passes.

---

## Phase 6: User Story 4 — Sign in with a code sent to your email (Priority: P1)

**Goal**: email code is the only sign-in, and every order mail leads back to the order.

**Independent Test**: quickstart § 4.

### Tests first

- [x] T034 [P] [US4] _(as built: the order-page tests are in `account-orders-page.integration.test.tsx`, beside the other order-page tests; the tenant's user flow is bound to the app registration in External ID, not named in the MSAL request, so the test checks only that the account MSAL instance is used, never the organiser's.)_ SPA tests:
  - `features/account/**/__tests__`: the sign-in copy asks for an email and a code, never a password, and the MSAL request uses the account tenant's user flow (`#7016`, FR-009).
  - `pages/__tests__/account-order-page.integration.test.tsx`: opening `/account/orders/{id}` signed out asks for sign-in first, then shows the order; signed in as an account the order is not linked to, it shows "This order is not in this account" with how to sign in with the order's email (`#7018`).
- [x] T035 [P] [US4] API IT (T2): a token from the account issuer whose email the tenant reports is accepted, a password-reset route or flow does not exist, and `#5011` is marked withdrawn in `specs/features/competitions.md` (FR-009).
- [x] T036 [US4] List the T6 scenarios `#7016` and `#7018` for `bjjeire-tests/specs/features/accounts.md`, against the local sign-in. Record `#7017` as preview-only (quickstart § 4 step 4).

### Implementation

- [x] T037 [US4] SPA: the sign-in UI and copy for the email code (`config/content/account.ts`), the "not in this account" state, and the signed-out redirect back to the order after sign-in. Makes T034 pass.
- [x] T038 [US4] Remove any password-reset copy, link or route left from BE2 (`#5011`). Makes T035 pass.
- [ ] T039 [US4] _(2026-12-01: the preview check is written in `docs/account-operations.md`; checking T005's plan waits for T005, the tenant, which is still open.)_ Check T005's terraform plan includes the email-OTP flow, and record the preview check for `#7017` in `docs/registration-operations.md`, or a new `docs/account-operations.md`.
- [x] T040 [US4] Living specs: `specs/features/accounts.md` US4, and traceability rows `#7016`–`#7018`.

**Checkpoint**: quickstart § 4 steps 1–3 pass locally. Step 4 runs in preview.

---

## Phase 7: User Story 5 — Deleting an account erases the person and keeps the accounting records (Priority: P1)

**Goal**: deletion releases orders, which never re-link. Inactive accounts are warned, then deleted.

**Independent Test**: quickstart § 5 and § Inactivity.

### Tests first

- [x] T041 [P] [US5] API ITs (T2):
  - `#7022`: after `DELETE /api/v1/account/me`, the account is gone, earlier sessions answer 401, and the tenant identity removal is requested.
  - `#7023`: owned and email-matched orders get `releasedAt` and lose `accountId`; status, payment, lines and `retainUntil` are unchanged; releasing twice changes nothing.
  - `#7024`: a new account with the same email lists no released order, but does list a guest order placed after the deletion.
  - `#7025`: the organiser dispatches and refunds a released order, and its mails go to the order's email with no account link.
  - `#7026`: a released order is removed by the existing TTL at `retainUntil`.
  - `#7027`: deletion with an open competition sign-up answers 409 `account-deletion-blocked`; an undispatched paid order does not block it.
  - FR-026: the audit log gets `ACCOUNT_DELETED` (actor `SELF`) and `ACCOUNT_ORDERS_RELEASED` with ids and counts only.
- [x] T042 [P] [US5] API IT (T2), `AccountInactivitySweepIT` with the fixed clock:
  - `#7033`: at 3 years without sign-in, one warning mail is sent and `inactivityWarnedAt` is set; signing in clears it.
  - `#7034`: at warning + 30 days, the account is deleted through the same path (actor `INACTIVITY`).
  - Accounts with an open sign-up or an undispatched paid order are skipped.
  - `lastSignInAt` is written at most once a day.
- [x] T043 [P] [US5] SPA test, `features/account/**/__tests__`: the delete dialog states what is erased, what is kept for six years, that kept orders never return, and that undispatched orders are still sent (`#7021`). The blocked state shows the cancel-sign-up message (`#7027`).
- [x] T044 [US5] _(listed 2026-12-02; tests not written)_ List the T6 scenarios `#7021`, `#7022` and `#7024` for `bjjeire-tests/specs/features/accounts.md`. Deletion scenarios use a fresh account per test, never the shared seed.

### Implementation

- [x] T045 [US5] _(as built 2026-12-02: `AccountDeleting` carries `deletedBy` too, for the release's audit actor; `Account.directoryObjectId` stores the `oid` so a deletion without the holder's token can still remove the tenant identity; audit actions follow the enum's PascalCase: `AccountDeleted`, `AccountOrdersReleased`, `AccountInactivityWarned`; the organiser's order list shows `releasedAt`)_ API:
  - **`account`:**
    - `AccountDeleting(accountId)` is published synchronously before erasure;
    - the published lookup gives the verified email while the account exists;
    - `DeletedAccount.deletedBy` is one of `SELF`, `ORGANISER` or `INACTIVITY`;
    - `lastSignInAt` and `inactivityWarnedAt`;
    - `AccountInactivitySweep` (`@Scheduled`, daily) and `AccountDeletionBlockers`.
  - **`order`:** `OrderRelease` listens to `AccountDeleting` (idempotent), adds a blocker for undispatched paid orders (inactivity only), and omits mail links for released orders.
  - **`registration`:** its existing listener moves to the new event, and it adds a blocker for open sign-ups.
  - **Mail:** the inactivity warning mail, with copy in the mail templates.
  - **Audit:** the new `AuditLog` actions.

  Makes T041 and T042 pass.
- [x] T046 [US5] SPA: the delete dialog copy and the blocked state, in `config/content/account.ts`. Makes T043 pass.
- [x] T047 [US5] Living specs:
  - `specs/features/accounts.md` US5;
  - `specs/features/competitions.md` "Account deletion": the event is renamed, and the anonymisation is unchanged;
  - traceability rows `#7021`–`#7027`, `#7033` and `#7034`;
  - `merch-order.md` documents `releasedAt`.

**Checkpoint**: quickstart § 5 passes, and the inactivity ITs are green.

---

## Phase 8: User Story 7 — The organiser handles account requests that arrive by email (Priority: P2)

**Goal**: find by exact email, view, delete with the self-service rules. No editing.

**Independent Test**: quickstart § 7.

### Tests first

- [x] T048 [P] [US7] _(as built 2026-12-03: `AccountAdminIT`; `AccountPrivacyIT` now pins the holder's routes and the two admin routes separately)_ API ITs (T2):
  - `#7030`: `GET /api/v1/account/admin?email=` with the exact, normalised email returns basic details, competitor details, a sign-ups summary and a linked-orders summary; a partial email answers 404.
  - `#7031`: `DELETE /api/v1/account/admin/{id}` has the same results as self-service, including the 409 refusal and audit actor `ORGANISER`.
  - `#7032`: an account token, an anonymous caller and a competitor-tenant token are refused; no PUT or PATCH route exists under `/api/v1/account/admin`.
- [x] T049 [P] [US7] SPA test, `pages/__tests__/admin-accounts.integration.test.tsx`: organiser sign-in comes first; search shows the account; delete confirms; there are no edit controls (`#7030`–`#7032`).
- [x] T050 [US7] _(listed 2026-12-03; tests not written)_ List the T6 scenarios `#7030` and `#7031` for `bjjeire-tests/specs/features/accounts.md`, signed in as the local organiser (ADR-0014).

### Implementation

- [x] T051 [US7] _(as built 2026-12-03: `AccountAdminService`; linked orders come through the published `AccountLinkedOrders`, implemented by `order/OrderAccountLinks`; index `ix_account_email`; a missing required query parameter is now 400 in `ApiExceptionHandler`)_ API: `AccountAdminController` in `account`. Put its `SecurityConfig` rule (writer authority) above every account and public pattern. It reuses the deletion path of T045. Makes T048 pass.
- [x] T052 [US7] _(as built 2026-12-03: the Accounts admin tab, shown while either flag is on (`#8005`); `lib/api-client.ts` sends the organiser token, never the account token, on `/account/admin`)_ SPA:
  - **Feature:** `features/account-admin`, with `pages/AdminAccountsPage.tsx` at `/admin/accounts`, behind organiser sign-in, gated by `['BjjEireCompetitions', 'Merch']` and outside the navigation.
  - **Copy:** in `config/content/account-admin.ts`.

  Makes T049 pass.
- [x] T053 [US7] Living specs: `specs/features/accounts.md` US7, and traceability rows `#7030`–`#7032`.

**Checkpoint**: quickstart § 7 passes.

---

## Phase 9: User Story 6 — Download everything BJJ Éire holds about you (Priority: P3)

**Goal**: one JSON file with all of the account holder's own data.

**Independent Test**: quickstart § 6.

### Tests first

- [x] T054 [P] [US6] API ITs (T2):
  - `#7028`: `GET /api/v1/account/me/export` returns `application/json` with `Content-Disposition: attachment; filename=bjjeire-account-data.json`. It holds the basic details, competitor details, every sign-up with payment, refund and medal, and every linked order.
  - `#7029`: it holds no other competitor's name, no organiser-only field and no payment provider id.
  - FR-026: each export is audited (`ACCOUNT_DATA_EXPORTED`), and the route is rate-limited per account.
- [x] T055 [P] [US6] SPA test, `features/account/**/__tests__`: "Download my data" requests the export and saves the file (`#7028`).
- [x] T056 [US6] List the T6 scenario `#7028` for `bjjeire-tests/specs/features/accounts.md`, as the seeded medallist.

### Implementation

- [x] T057 [US6] API:
  - **`account`:** the `AccountDataContributor` interface and the export route.
  - **`registration` and `order`:** their contributors.

  Makes T054 pass.
- [x] T058 [US6] SPA: the export button, with copy in `config/content/account.ts`. Makes T055 pass.
- [x] T059 [US6] Living specs: `specs/features/accounts.md` US6, and traceability rows `#7028` and `#7029`.

**Checkpoint**: quickstart § 6 passes.

---

## Phase 10: Acceptance suite refactor in `bjjeire-tests` (research R12)

**Purpose**: the owner asked for old acceptance tests to be removed and replaced from the refactor, not patched. The scenario blocks come from T016, T023, T030, T036, T044, T050 and T056, and this phase finishes them. The tests themselves are written in that repo with `/cover-feature accounts`, in its own dev container.

- [x] T060 _(2026-12-03: every listed issue has a block, a Held entry or, for `#7016`, a Rejected line; Coverage rows added for slices 5–7 and the moved `#5006`, `#5010`, `#5011`.)_ Finish `/workspaces/bjjeire-tests/specs/features/accounts.md`:
  - every T6 issue of spec § Acceptance Coverage: `#7001`–`#7004`, `#7006`, `#7008`, `#7009`, `#7011`, `#7012`, `#7016`, `#7018`, `#7021`, `#7022`, `#7024`, `#7028`, `#7030`, `#7031`;
  - flags and seeds named per scenario;
  - paid-order scenarios held, as in `shop.md`.

  Follow that repo's `AGENTS.md` and `playwright-bdd` skill for titles.
- [x] T061 [P] _(2026-12-03: the blocks moved 2026-11-30; the Held `#5006`/`#5010` entry moved to `accounts.md`; `#5011` stays withdrawn; the "saved a profile" sign-in steps renamed, with the matching `test.step` titles.)_ In `/workspaces/bjjeire-tests/specs/features/competitions.md`:
  - move the account and profile scenarios (`#5006`, `#5010`, `#5012`, `#5039`) to `accounts.md`, reworded for the account;
  - retire `#5011` (password reset) with a note that keeps its id;
  - rename sign-in steps from competitor to account.

  Sign-up, results and leaderboard scenarios keep their behaviour.
- [x] T062 [P] _(2026-12-03: `#6011` was withdrawn 2026-11-29; no key scenario remains; the note now points to the `#7018` order-link blocks.)_ In `/workspaces/bjjeire-tests/specs/features/shop.md`: retire the scenarios that read an order through its emailed link or `X-Order-Key` (`#6011`'s key path), with a note that keeps their ids, and replace them with pointers to `accounts.md`.
- [ ] T063 List for `/cover-feature accounts` the code that this refactor removes or replaces. It lands with the tests, in one bjjeire-tests pull request:
  - `tests/features/competitions/competitions-account.ui`, `competitions-profile.api` and `competitions-competitor-access.api` (moved to `tests/features/accounts/`);
  - `src/ui/pages/competitions/competitor-sign-in.page.ts` and `competitor-profile.page.ts` (become `src/ui/pages/account/*`);
  - `src/api/features/competitions/competitor.service.ts` (becomes `src/api/features/account/account.service.ts`);
  - the competitor routes in `src/api/support/routes.ts`, the header constants, and `src/shared/config/profile-defaults.ts`;
  - the local sign-in call to `POST /api/v1/local-sign-in/competitor`, now `/api/v1/local-sign-in/account` (renamed in slice 1), and the profile body, which nests the competitor fields under `competitorDetails`;
  - every order-key helper.

  Also regenerate `src/api/generated/zod.gen.ts` from the new OpenAPI document.
- [x] T064 _(2026-12-03, branch `004-accounts-acceptance-refactor`: every `competitor-*` value in `AccountNavTestIds`, `AccountSignInTestIds` and `AccountProfileTestIds` is now `account-*`; `competitor-details-step` keeps its name. bjjeire-tests reads the old values in `src/ui/pages/sections/header.constants.ts`, `competitions/competitions.constants.ts` and `accounts/accounts.constants.ts`: T063 must switch them, and this must not be released before it.)_ Switch the test-id **values** from competitor to account names in `constants/accountDataTestIds.ts` in this repo, in the same release as T063, so neither suite breaks between the two pull requests.

**Checkpoint**: `bjjeire-tests` has no competitor or order-key test left, and `accounts.md` lists every T6 issue.

---

## Phase 11: Polish and verification

- [ ] T065 Run `mvn clean verify`, and show the output.
- [ ] T066 Run `cd src/bjjeire-app && npm run lint && npm run typecheck && npm test && npm run test:integration && npm run test:pact && npm run build`, and show the output.
- [ ] T067 Confirm the OpenAPI breaking check passes, with only the T004 accepted breaks, and that the Pact consumer contracts are published for the new routes.
- [ ] T068 Search the SPA copy and the mails for "competitor account", "#key=" and "password". None remain outside the competition sign-up and its eligibility wording (`#7002`, FR-009, FR-014).
- [ ] T069 Run `spec-verifier` against the spec and the full diff, and fix every FAIL. Run `qa-subagent` per quickstart § 1–7 against the local stack, including phone width and all three themes.
- [ ] T070 Set the spec's status to `Implemented — living spec: specs/features/accounts.md`.

---

## Dependencies & Execution Order

### Phase dependencies

- **Phase 1** (setup) has no dependency. T005 and T006 run alongside, in their own repos.
- **Phase 2** (rename) depends on T001–T004 and blocks every story.
- **US1** (Phase 3) depends on Phase 2.
- **US2** (Phase 4) depends on US1: it needs the account tabs and the either-flag gate.
- **US3** (Phase 5) depends on US2: it needs `accountId` and the account order routes.
- **US4** (Phase 6) depends on US2 for the mail links, and on T005 for the tenant flow (preview check only).
- **US5** (Phase 7) depends on US3: release covers email-matched orders.
- **US7** (Phase 8) depends on US5: it reuses the deletion path.
- **US6** (Phase 9) depends on US2: orders appear in the export. It can run alongside US5 and US7.
- **Phase 10** (acceptance) takes each story's scenario blocks as they ship. T063 and T064 land together after Phase 9.
- **Phase 11** comes last.

### Within each story

The failing tests are written and run first, and must fail for the intended reason. Then API before SPA, then the living spec and traceability in the same pull request.

### Parallel opportunities

- **Phase 1:** T003, T004, T005 and T006.
- **Phase 2:** T010 and T011 after T009 starts the package move.
- **Within each story:** the API and SPA test tasks marked [P].
- **Across stories:** US6 alongside US5 and US7, once US2 is in.

## Parallel example: User Story 2

```text
T020 API ITs: order linking, account routes, checkout-status, removed key routes
T021 API IT: order mail links
T022 SPA tests: checkout prefill, account orders pages, return page, basket resume
```

## Implementation strategy

### MVP

Phases 1–3: the decisions, the rename and one account. The account works for both features, with nothing yet in Orders.

### First release worth announcing

Add US2, US3 and US4. Signed-in orders, guest orders by verified email and email-code sign-in together give the order history the owner asked for.

### Before switching on in production

US5 is required. Erasure and the release rules must exist before real accounts hold order history. US7 and US6 follow.

### One pull request per phase

Each phase is one pull request in this repo. Phase 1's infra tasks and Phase 10's tests are pull requests in their own repos, linked from this repo's pull request.

## Notes

- The site is not live, so no task migrates data. `#7005`, `#7019` and `#7020` are withdrawn and have no task.
- Never commit or push from the build session unless asked. In the infra repos, never `terraform apply`, install a chart, or push.
- Every test names its issue: `@Tag("#70NN")` in JUnit, and the issue in the Vitest `it` title.
