# Implementation Plan: BJJ Éire Accounts and Order History

**Branch**: `004-accounts-order-history` | **Date**: 2026-11-29 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/004-accounts-order-history/spec.md`

## Summary

The competitor account becomes the one BJJ Éire account, for competitions and merch. The site is not live, so this is a clean refactor with no migration. There are four threads:

- **Rename and split** (research R1, R11):
  - **API:** `competitor` becomes `account` across packages, routes, collections, authority and config.
  - **Account fields:** the account holds basic details, and competitor details become an optional sub-document asked for at the first competition sign-up.
  - **SPA:** one `/account` area with Details, Sign-ups and Orders.
- **Sign-in** (R2, R3):
  - **Tenant:** the External ID tenant, created in the terraform repo, offers email one-time passcode only.
  - **Verified email:** the token's email claim is therefore the verified email.
  - **Local stack:** the local sign-in stands in.
- **Orders in the account** (R4, R5):
  - **Linking:** an order placed signed in records its account. Guest orders link at read time by verified email.
  - **Order key removed:** the key and secret link are gone (ADR-0018 superseded). Mails link to `/account/orders/{id}`.
  - **Return page:** it reads payment state by the Stripe session id.
- **Lifecycle** (R6–R9):
  - deletion releases orders, and a release is never re-linked;
  - self-service JSON export;
  - organiser find-and-delete by exact email;
  - inactive accounts warned at 3 years and deleted 30 days later.

The acceptance suite in `bjjeire-tests` is refactored to match. Competitor and order-key suites are removed and replaced by a new `accounts` feature (R12).

## Technical Context

**Language/Version**: Java 25 (API) · TypeScript 5.x / React 19 (SPA) · Terraform (tenant, in `bjjeire-terraform-azurerm-aks`)

**Primary Dependencies**:
- API: Spring Boot 4.1, Spring Security resource server (two issuers, unchanged mechanism), Spring Data MongoDB, Spring Modulith events (ADR-0017), `stripe-java` (existing), mail (existing).
- SPA: MSAL for the account tenant (existing library, renamed config).
- Terraform: `azuread`, plus `microsoft/msgraph` for the External ID user flow (R2).

**Storage**: MongoDB. `Account` and `DeletedAccount` replace `Competitor` and `DeletedCompetitor`. `MerchOrder` gains `accountId` and `releasedAt` and loses `accessKey`, with two new indexes ([data-model.md](data-model.md)). `AuditLog` gets new actions.

**Testing**: JUnit + Testcontainers (API) · Vitest unit/integration/browser + Pact (SPA) · Playwright in `bjjeire-tests` (refactored, R12)

**Target Platform**: AKS (Flux) · local docker-compose

**Project Type**: Modular monolith (API + SPA in this repo; acceptance in `bjjeire-tests`; tenant in the terraform repo; config in `bjjeire-gitops` and `bjjeire-deploy`)

**Performance Goals**:
- The orders section loads in under 2 s for an account with 100 orders, using the two partial indexes.
- The sign-in touch writes at most once a day per account (R9).

**Constraints**:
- **ADR-0002:** the renames and removals are deliberate breaks, listed in `contracts/openapi-accepted-breaks.txt` with a reason, in the same pull request that changes them.
- **Fail-closed:** account routes 404 when both flags are off. The API refuses to start outside `local` with a placeholder account issuer while either flag is on.
- **ADR-0017:** events carry ids only. `AccountDeleting` carries the account id, and listeners read anything else through the `account` module's API before the account is erased.
- **Copy and themes:** copy in `config/content/account.ts`, test ids in `constants/accountDataTestIds.ts`, and all three themes.
- **Not edited here:** generated API types. CI rebuilds them, and the handwritten `types/account.ts` follows.

**Scale/Scope**: hundreds to low thousands of accounts, hundreds of orders a year, one organiser.

## Constitution Check

*GATE: Must pass before research. Re-check after design.*

- [x] **Package-by-feature (ADR-0001).**
  - `account` replaces `competitor` and owns identity, details, deletion, export orchestration, inactivity and organiser lookup.
  - `order` owns linking, release and account order routes.
  - `registration` takes eligibility.
  - Cross-feature calls go through `account`'s published interfaces: account lookup, `AccountDataContributor`, `AccountDeletionBlockers`, and the `AccountDeleting` event. Nothing goes into `common`.
- [x] **Wire shape (ADR-0002).** There's a design contract in [contracts/contract.yaml](contracts/contract.yaml), with Pact updates for the SPA consumer and the accepted-breaks entries for the renames and removals.
- [x] **CI aggregator (ADR-0003).** No new job. Existing path filters cover `src/**`, `seeder/**` and `specs/**`.
- [x] **Themes and strings (ADR-0011, ADR-0008).** New copy and test ids are centralised; the old `uiContent.competitor` and competitor test ids are renamed in the same change as `bjjeire-tests` (R12).
- [x] **No new cloud stack.** The External ID tenant was already planned (ADR-0012); this plan creates it in Terraform. There is no new store.
- [ ] **Principle V changes.** This needs an ADR and constitution **1.4.0**. It is listed in Complexity Tracking.
  - **Competitor routes become account routes.** They are gated by either flag.
  - **The guest order read with a key is removed**, and a public `checkout-status` route by Stripe session id is added.
  - **`POST /api/v1/order`** accepts an optional account token.
  - **New organiser routes.**

  **Gate result:** passes once **ADR-0019** and constitution 1.4.0 land in slice 0, before any route changes. This is the same path ADR-0012, 0013 and 0016 took.

*Re-check after Phase 1 design*: unchanged.
- The data model adds no geo fields and no `isAvailable`.
- Enum wire values follow the existing `UPPER_SNAKE` exception: `CONFIRMED`, `NOT_PAID`, and `SELF` / `ORGANISER` / `INACTIVITY`.
- No route takes an account id except the organiser's delete, so no account can address another (`#7010`, `#7032`).

## Decisions to record

- **ADR-0019 "One BJJ Éire account; orders are read only through it"** (new, slice 0):
  - **Amends ADR-0012:** the competitor role becomes the account role, sign-in is email code only, and the email claim is trusted as verified (R2, R3).
  - **Amends ADR-0016:** checkout may carry an account token, and a present but invalid token is refused (R10).
  - **Supersedes ADR-0018:** the order key and secret link are removed, mails link to the account, and the return page uses the Stripe session id (R5).
  - **Records:** released orders and their never-re-link rule (R6), and the inactivity policy (R9).
- **Constitution 1.4.0:** principle V's competitor and guest-order paragraphs are rewritten, with a migration line. Nothing is live, so no data moves.
- **AGENTS.md table row:** "Accounts, `account` package, `ROLE_ACCOUNT`, released orders, `checkout-status`" → ADR-0019.

## Project Structure

### Documentation (this feature)

```text
specs/004-accounts-order-history/
├── spec.md
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/contract.yaml
├── checklists/requirements.md
└── tasks.md            # /speckit-tasks
```

On shipping, each slice's behaviour moves into living files:
- `specs/features/accounts.md` (new);
- `specs/stc/accounts/{spec.md,contract.yaml,traceability.md}` (new);
- edits to `specs/features/competitions.md` (BE2) and `specs/features/shop.md` (FR-015, FR-016, `#6011`);
- `specs/database-contracts/account.md`, which replaces `competitor.md`, and edits to `merch-order.md`.

### Source Code

```text
src/bjjeire-api/src/main/java/com/bjjeire/api/
├── account/                  # renamed from competitor/ (R1)
│   ├── Account.java, CompetitorDetails.java, DeletedAccount.java
│   ├── AccountController.java              # /api/v1/account/me, /me/export
│   ├── AccountAdminController.java         # /api/v1/account/admin (R8)
│   ├── AccountService*.java, AccountDeletion.java, AccountDeleting.java (event)
│   ├── AccountDataContributor.java, AccountDeletionBlockers.java (published interfaces)
│   ├── AccountInactivitySweep.java         # R9
│   └── IdentityDirectory*, MongoRevokedAccounts.java
├── registration/             # + Eligibility, EligibleDivisionController (moved); listener on AccountDeleting;
│                             #   AccountDataContributor and AccountDeletionBlockers for sign-ups
├── order/                    # - OrderAccessKeys, X-Order-Key routes; + AccountOrderController (/api/v1/account/orders),
│                             #   CheckoutStatus route, OrderRelease listener, contributors; mails link to the account
└── config/                   # SecurityConfig: ROLE_ACCOUNT, either-flag gate, optional token on POST /order,
                              #   organiser account rules first; LocalSignInTokens: account issuer

src/bjjeire-app/src/
├── features/account/         # renamed from features/competitor/; details form, competitor-details form,
│                             #   orders list and details, delete dialog, export button
├── features/merch/           # checkout prefill and token; return page; basket resume from session storage
├── features/account-admin/   # /admin/accounts
├── lib/account-auth.ts, lib/account-msal-config.ts   # renamed
├── pages/AccountPage.tsx (tabs), AccountOrdersPage.tsx, AccountOrderPage.tsx, CheckoutCompletePage.tsx, AdminAccountsPage.tsx
│   (removed: OrderPage.tsx)
├── config/content/account.ts, constants/accountDataTestIds.ts
└── config/features.ts        # account routes need BjjEireCompetitions OR Merch (FeatureFlagRequirement, as #6028)

seeder/data-test/accounts/    # renamed from competitors/; + shopper account; + seeded orders (owned and guest)

# other repos (edited from this container, never applied or pushed from here)
bjjeire-terraform-azurerm-aks/  # External ID tenant, account API and SPA registrations, email-OTP user flow;
                                #   renamed Key Vault secrets (bjj-api-account-*)
bjjeire-gitops/, bjjeire-deploy/ # renamed env vars and values (ACCOUNT_ISSUER_URI, ...)
bjjeire-tests/                  # R12: tests/features/accounts/ (new); competitor suites and order-key helpers removed;
                                #   specs/features/accounts.md (new); competitions.md and shop.md retire replaced scenarios
```

**Structure Decision**: follow the existing feature slices. `account` replaces `competitor` in place, and no new top-level layout is added.

## Slices

Each slice ends green on `mvn clean verify` and the frontend checks, with its living-spec and traceability updates.

0. **Decisions and plumbing.**
   - **Records:** ADR-0019, constitution 1.4.0, and the AGENTS.md row.
   - **Rename** `competitor` to `account` end to end (R1): API, config, seed and SPA. Behaviour is unchanged, existing tests are renamed and green, and the accepted-breaks entries are added.
   - **Other repos:** terraform (tenant and email-OTP flow), and renames in gitops and deploy.
   - **Fail-closed start check** for the placeholder issuer.
1. **One account (US1, `#7001`–`#7004`).**
   - the either-flag gate for routes, nav and SPA routes;
   - the profile split, with the competitor-details step in sign-up;
   - the `/account` tabs.
2. **Orders in the account (US2, `#7006`–`#7011`).**
   - **Orders:** `accountId` on create, checkout prefill and token, and the account order routes and pages.
   - **Key removal:** the key is removed, with the return page by session id and the basket resume.
   - **Mails:** they link to the account.
3. **Guest orders by verified email (US3, `#7012`–`#7015`).** The read-time rule, the indexes and the unverified-email notice.
4. **Sign-in by code (US4, `#7016`–`#7018`).** The SPA sign-in copy and flow for email code, and the "not in this account" state. The tenant flow comes from slice 0, and `#7017` is checked in preview.
5. **Deletion and inactivity (US5, `#7021`–`#7027`, `#7033`, `#7034`).** `AccountDeleting` with order release, the warning copy, the inactivity sweep and mail, and audit.
6. **Export and organiser tools (US6, US7, `#7028`–`#7032`).** Contributors, export, `/admin/accounts`.
7. **Acceptance refactor (R12), in `bjjeire-tests`.**
   - **Specs first:** this repo's slices add the scenario blocks to `specs/features/accounts.md` as each ships, and retire replaced scenarios in `competitions.md` and `shop.md`.
   - **Then tests:** `/cover-feature accounts` in that repo deletes the old competitor and order-key suites and helpers, regenerates the zod types, and writes the new suites.

## Complexity Tracking

| Violation | Why Needed | Simpler Alternative Rejected Because |
|-----------|------------|-------------------------------------|
| Principle V rewritten (account routes gated by either flag, optional token on guest checkout, public checkout-status, organiser account routes) | One account across two features, with orders readable only through it (spec FR-001, FR-013, FR-014) | Keeping competitor-only accounts leaves shoppers without order history. Keeping the order key keeps a second, weaker read path the owner chose to remove (clarification Q2) |
| Breaking API renames and removals | "Competitor" no longer names the account; the order key is gone | Aliases or dual routes protect no client: nothing is live (R1) |
| Terraform `msgraph` provider for the tenant user flow | `azuread` cannot manage External ID user flows (R2) | A manual portal step would leave the one control that makes emails verified outside code review |
