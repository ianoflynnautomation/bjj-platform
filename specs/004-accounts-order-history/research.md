# Research: BJJ Éire Accounts and Order History

Each entry records a decision the plan rests on. Codebase facts were checked on 2026-11-29 in this repo, `bjjeire-terraform-azurerm-aks`, `bjjeire-gitops`, `bjjeire-deploy` and `bjjeire-tests`.

## Starting point

- **Account today.** It is a competitor account:
  - package `competitor`, collections `Competitor` and `DeletedCompetitor`;
  - routes under `/api/v1/competitor/me` (GET, PUT, DELETE, `/history`);
  - authority `ROLE_COMPETITOR`, from the second issuer (ADR-0012);
  - config `bjjeire.competitor-auth` and `bjjeire.competitor-directory`;
  - the SPA's `features/competitor`, `lib/competitor-auth.ts` and `lib/competitor-msal-config.ts`.
- **Deletion.** `CompetitorAccountDeleting` is published synchronously before deletion, so `registration` anonymises sign-ups. `IdentityDirectory` (Graph) removes the tenant identity, and `MongoRevokedCompetitors` refuses earlier sessions.
- **Orders.** They are guest-only:
  - `MerchOrder.accessKey` (SHA-256), read with `X-Order-Key` (ADR-0018);
  - the SPA reads them at `/shop/orders/:id#key=…`;
  - unpaid checkouts are resumed with `POST /api/v1/order/{id}/checkout` and the key.
- **The tenant does not exist yet.** In `bjjeire-terraform-azurerm-aks`, `competitor_tenant_id` and `competitor_api_audience` (`variables.tournament.tf`) are all-zero placeholders that feed two Key Vault secrets. No user flow is managed in code.
- **Nothing is live.** There are no production accounts, orders or mails to migrate (clarification Q1).

## R1. Rename `competitor` to `account` everywhere, now

- **Decision.** Rename every layer while nothing is live:
  - **API:** package `competitor` becomes `account`; routes `/api/v1/competitor/me…` become `/api/v1/account/me…`.
  - **Data:** collections `Competitor` and `DeletedCompetitor` become `Account` and `DeletedAccount`.
  - **Auth:** authority `ROLE_COMPETITOR` becomes `ROLE_ACCOUNT`; config `bjjeire.competitor-auth` and `bjjeire.competitor-directory` become `bjjeire.account-auth` and `bjjeire.account-directory`, with matching environment variables, Key Vault secret names and Helm values.
  - **SPA:** `features/competitor` becomes `features/account`, and `lib/competitor-auth.ts` becomes `lib/account-auth.ts`.
  - **Kept:** the competitor-only pieces keep their domain names. `CompetitorDetails` stays a sub-document of `Account`, and eligibility moves to `registration`, which owns it.
- **Rationale.** "Competitor" now means only the competition role, so keeping it as the account's name would mislead every future change. The rename is free now (no data, no clients, no infra) and costly later. ADR-0002 allows a deliberate break with a line in `contracts/openapi-accepted-breaks.txt`.
- **Alternatives considered.**
  - **Keep internal names and rename only the copy:** cheaper today, but leaves a permanent mismatch between code and product.
  - **Run both route sets:** there is no client to protect.

## R2. Email-code sign-in in the External ID tenant

- **Decision.** The External ID tenant uses one sign-up and sign-in flow, with **email one-time passcode** as the only method (FR-009).
  - The API trusts the `email` claim from that issuer as verified. The tenant can only issue tokens to someone who proved control of the address.
  - The tenant, its app registrations and its flow are created in `bjjeire-terraform-azurerm-aks`. The `azuread` provider has no resource for External ID user flows (`authenticationEventsFlows`), so the flow is managed with the `microsoft/msgraph` provider, or as a documented Graph call in that repo's runbook if the provider cannot express it.
  - Code length, 10-minute expiry, single use and lockout are the tenant's built-in behaviour (`#7017`). No code is generated or checked by BJJ Éire.
- **Rationale.** A code proves the email, so verification is guaranteed by construction instead of checked per account (`#7012`, `#7013`). It also removes password storage, reset flows and credential-stuffing exposure.
- **Alternatives considered.**
  - **Email and password with verification:** keeps a password and a reset flow; rejected in clarification Q1.
  - **BJJ Éire sending its own codes:** BJJ Éire would become an identity provider (rate limits, lockout, abuse). Rejected.
  - **Google or Apple:** out of scope (spec assumptions).
- **Safeguard.** The API refuses to start, in any profile but `local`, if the account issuer is the placeholder while `BjjEireCompetitions` or `Merch` is on. This is the same fail-closed stance as the Stripe placeholders.

## R3. When an email counts as verified

- **Decision.** `Account.email` is set only from the validated token's `email` claim, lower-cased and trimmed, and refreshed on every authenticated save and sign-in touch (R9). If the claim is absent, `email` is null. Such an account sees only orders it placed while signed in (`#7013`), and its orders section tells the holder their email could not be confirmed.
  - The local sign-in (ADR-0014) issues the claim directly, so it counts as verified there.
  - Matching is case-insensitive and trims only; dots and `+` tags are significant (`#7014`).
- **Exception to FR-011 (built in slice 2).** An account token with no `email` claim still owns the order by id; only its receipt goes to the email typed at checkout. No guest order ever links by a typed address.
- **Rationale.** With email-code sign-in every real token carries a verified email. The null path covers a misconfigured tenant safely rather than trusting a typed address.

## R4. Linking orders to an account

- **Decision.** `MerchOrder` gains:
  - **`accountId`** (nullable): set at creation when `POST /api/v1/order` carries a valid account token (`#7007`). The checkout email is then the account's email, never the body's (`#7006`, FR-011).
  - **`releasedAt`** (nullable): set when the owning or email-matched account is deleted (R6).

  The orders an account sees are:
  `accountId == me` OR (`accountId` absent AND `releasedAt` absent AND `email == my verified email`).
  - This is computed at read time. No claim step writes anything, so a change of verified email moves guest orders with it (`#7015`) and the rule cannot drift.
  - **Two new indexes:** `ix_order_account_created` (`accountId`, `createdAt` desc, partial on `accountId` existing), and `ix_order_guest_email_created` (`email`, `createdAt` desc). As built (slice 3), not partial: a MongoDB partial filter cannot express "field absent", so the query checks `accountId` and `releasedAt` on the email's few orders.
- **Rationale.** Read-time linking is what established shops do for "orders appear when you sign in with that email". It makes `#7012` hold retroactively without a back-fill job. Ownership by id makes signed-in orders survive an email change.
- **Alternatives considered.**
  - **Copy `accountId` onto matching guest orders at sign-in:** a claim job that must also undo itself on an email change. More states, same result.
  - **Match by email only, even for signed-in orders:** loses orders after an email change.

## R5. Removing the order key (ADR-0018 superseded)

- **Decision.**
  - **Removed:** `MerchOrder.accessKey`, `OrderAccessKeys`, the `X-Order-Key` header, `GET /api/v1/order/{id}`, the guest `POST /api/v1/order/{id}/checkout`, and the SPA page `/shop/orders/:id`.
  - **Order mails:** every mail links to `/account/orders/{id}` (FR-015). Mails about a released order carry no link (`#7025`).
  - **Return page.** Stripe's `success_url` becomes `/shop/checkout/complete?session_id={CHECKOUT_SESSION_ID}`. The new public route `GET /api/v1/order/checkout-status?session={id}` returns only the order number and a payment state (`AWAITING_PAYMENT`, `CONFIRMED`, `NOT_PAID`) (FR-014a). It answers 404 for an unknown session, and for a session created more than 24 hours ago.
  - **Resuming an unpaid guest checkout.** The checkout response's Stripe URL and expiry are kept in the browser's session storage. The basket page offers "Return to payment" while the hold lasts and asks checkout-status whether payment has already landed. A signed-in holder resumes from the account with `POST /api/v1/account/orders/{id}/checkout`.
- **Rationale.** The Stripe Checkout session id is unguessable, short-lived and already in the return URL. That is Stripe's documented pattern for a success page, and it reveals no personal data. No secret that opens an order exists anywhere in mails or links.
- **Alternatives considered.**
  - **A status route keyed by order id:** ObjectIds are partly predictable, so it would reveal order numbers and payment state to guessers.
  - **Keep the key for the return page only:** a second access mechanism to secure and test for one page.

## R6. Deleting an account, and released orders

- **Decision.** `AccountDeleting(accountId)` replaces `CompetitorAccountDeleting`. It is synchronous and published before anything is erased, as today; events carry ids only (ADR-0017).
  - **`registration`:** anonymises sign-ups exactly as now (FR-022).
  - **`order`:** reads the account's verified email through the `account` module's published API (the account still exists at that moment), then sets `releasedAt` and removes `accountId` on every order that is the account's or email-matched. It is idempotent: an order already released is left alone.
  - **Then** the account is erased, the tenant identity removed, and the session revoked, as today (`#7022`).
  - **Released orders keep their retention:** `retainUntil` is unchanged (`#7026`). They stay fully actionable by the organiser, and their mails omit the account link (`#7025`).
  - **An open merch order never blocks deletion** (FR-021). The existing open-sign-up refusal stays (`#7027`).
- **Rationale.** GDPR Art. 17(3)(b) lets accounting records outlive the account. Unlinking plus the release marker keeps "deleted means deleted" true for the person (`#7024`).

## R7. Data export

- **Decision.** `GET /api/v1/account/me/export` returns one JSON document (`Content-Disposition: attachment; filename=bjjeire-account-data.json`).
  - Each feature contributes its own section through an `AccountDataContributor` interface published by `account`: `registration` gives sign-ups, payments, refunds and medals; `order` gives linked orders.
  - It contains no other person's data: division lists, organiser fields and payment provider ids are excluded (`#7029`).
  - Exports are rate-limited to a few per hour per account, and each one is audited (FR-026).
- **Rationale.** JSON is the machine-readable portability format the regulation expects. Contributors keep each feature owning its own data (ADR-0001).

## R8. Organiser account tools

- **Decision.**
  - **Routes:** `GET /api/v1/account/admin?email=` (exact, normalised email; one result or 404) and `DELETE /api/v1/account/admin/{id}` (the same path as self-service deletion, recorded with the organiser as actor). Both need the writer authority, and their rule sits above every public and account pattern in `SecurityConfig`.
  - **No editing route exists** (FR-030).
  - **SPA:** `/admin/accounts`, behind organiser sign-in, outside the site navigation like the other admin screens.
- **Rationale.** Lookup by exact email only gives the organiser what an incoming request names, without a browsable list of people.

## R9. Inactivity

- **Decision.**
  - **`Account.lastSignInAt`:** updated on any authenticated account request when the stored value is more than a day old. That is one write a day at most.
  - **`AccountInactivitySweep`** runs daily:
    - with no sign-in for 3 years and no warning yet, it sends the warning mail and sets `inactivityWarnedAt`;
    - once `inactivityWarnedAt` is 30 days old with still no sign-in, it deletes through the R6 path, recorded as automatic.
  - **Skipped:** an account with an open competition sign-up or an undispatched paid order. Each feature answers through an `AccountDeletionBlockers` contributor.
  - **Signing in** clears `inactivityWarnedAt`.
  - Tested with the fixed `MongoIntegrationTest` clock.
- **Rationale.** This is the storage-limitation principle with a fair warning (clarification Q4).

## R10. Who may call what

- **Decision.**
  - **Account routes** (`/api/v1/account/me/**`) need `ROLE_ACCOUNT`. They are reachable while `BjjEireCompetitions` or `Merch` is on; with both off they answer 404 before authentication (`#7001`).
  - **`/api/v1/account/orders/**`** additionally needs `Merch`. Registration routes keep `BjjEireCompetitions`.
  - **`POST /api/v1/order`** accepts no token (guest) or a valid account token. A token that is present but invalid answers 401: it is never silently treated as a guest.
  - **The organiser token** is never accepted as an account token, and the reverse holds too (ADR-0012's separation stands).
- **Rationale.** This keeps fail-closed flags (principle V). An invalid token falling back to guest would hide expired sessions behind unlinked orders.

## R11. Profile split

- **Decision.**
  - **`Account`:** `firstName` and `lastName` (basic details, required at first save) and `email`.
  - **`CompetitorDetails`:** an optional sub-document holding nationality, date of birth, gender, belt, academy, affiliation, phone and address, with the existing validation.
  - **`profileComplete`** keeps its meaning (the six sign-up fields) and moves onto competitor details.
  - **Sign-up:** if the details are missing, the competition sign-up first opens a competitor-details step and then returns to division choice (`#7004`).
- **Rationale.** People who only shop are no longer asked for date of birth or belt (data minimisation). Sign-up rules are unchanged (FR-005).

## R12. Acceptance suite refactor (`bjjeire-tests`)

- **Decision.** The refactor replaces, rather than patches, the suites tied to the old model. It runs in `bjjeire-tests` with `/cover-feature accounts` after this repo's slices land.
  - **Removed or rewritten.**
    - **Competitor suites:** `competitions-account.ui`, `competitions-profile.api` and `competitions-competitor-access.api` move into a new `tests/features/accounts/` area.
    - **Pages and services:** `competitor-sign-in.page.ts`, `competitor-profile.page.ts` and `competitor.service.ts` become `account-*` equivalents.
    - **Order-key paths:** any shop scenario or helper that reads `/shop/orders/:id#key=` or sends `X-Order-Key` is removed.
    - **Retired scenarios:** scenarios citing withdrawn or replaced issues (`#5011` password reset, `#6011`'s key link) are retired in `specs/features/competitions.md` and `shop.md`, with a note that keeps their ids.
  - **Added.** A new acceptance spec, `specs/features/accounts.md`, covers the T6 issues of this spec: `#7001`–`#7004`, `#7006`, `#7008`, `#7009`, `#7011`, `#7012`, `#7016`, `#7018`, `#7021`, `#7022`, `#7024`, `#7028`, `#7030` and `#7031`. It uses local sign-in (ADR-0014), and paid-order scenarios are held until a test payment can be completed, as in the shop.
  - **Kept, renamed only.** Sign-up, results and leaderboard suites keep their scenarios. Their sign-in helper and routes are renamed.
  - **Shared code.** `src/api/generated/zod.gen.ts` is regenerated from the new OpenAPI, and `routes.ts` and the header constants are updated.
- **Rationale.** The owner asked for old tests to be removed and replaced, not patched. Tests that cite withdrawn issues would assert behaviour that no longer exists.
