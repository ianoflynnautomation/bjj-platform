---
feature: accounts
ssot: specs/features/accounts.md
database: specs/database-contracts/account.md, specs/database-contracts/merch-order.md
api_package: com.bjjeire.api.account, com.bjjeire.api.order, com.bjjeire.api.registration
spa: src/bjjeire-app/src/features/account, src/bjjeire-app/src/features/merch, src/bjjeire-app/src/features/account-admin
acceptance: bjjeire-tests/tests/features/accounts/
status: living (US1–US5, US7; #7017 checked in preview only); draft (US6, not built)
---

# STC: Accounts and order history

**Requirements**: `bjjeire/requirements` · accounts epic (`#7001`–`#7034`, provisional; the epic and issues do not exist yet). Design record: [specs/004-accounts-order-history/](../../004-accounts-order-history/spec.md). Withdrawn: `#7005`, `#7019`, `#7020` (2026-11-29, the site is not live).

## User intent

A member of the public has one BJJ Éire account, for BJJ Éire competitions and
merch. It is reachable while `BjjEireCompetitions` **or** `Merch` is on, and
absent while both are off. The account needs only a name; competitor details
are asked for at the first competition sign-up. Account tokens come from the
account issuer (`ROLE_ACCOUNT`, ADR-0012, ADR-0019) and never carry organiser
authority.

Narrative SSOT: [specs/features/accounts.md](../../features/accounts.md).

## Acceptance criteria

### User Story 1 — One account (built)

### `#7001` — One account entry point while either feature is on (P1)

Given `BjjEireCompetitions` or `Merch` is on,
When a visitor looks at the navigation,
Then they see one account entry point,
And with both off there is no entry point, no account page, and every `/api/v1/account/**` route answers 404 before authentication.

**Owns**: T2 `BjjEireCompetitionFeatureOffIT` (routes absent with both off, before authentication), with T1 `AccountFeatureGateFilterTest` (every flag combination) and `AccountTokenRoutingTest` (account tokens reach the account tenant with either on); T3 `navigation.unit.test.tsx` and T4 `app-routes.integration.test.tsx` for the entry point and pages.
**Does not own**: T6 repeats one journey only.

### `#7002` — The account shows Details, Sign-ups and Orders by flag (P1)

Given a signed-in account holder,
When they open their account,
Then they see their details, a sign-ups section only while `BjjEireCompetitions` is on, and an orders section only while `Merch` is on,
And no visible text calls it a competitor account.

**Owns**: T4 `account-page.integration.test.tsx`.

### `#7003` — Creating an account asks only for basic details (P1)

Given a visitor creating an account,
When they save `PUT /api/v1/account/me` with a first and last name only,
Then the account exists with `competitorDetails: null` and `profileComplete: false`.

**Owns**: T2 `AccountIT`; T4 `profile-page.integration.test.tsx` for the form asking for names only.

### `#7004` — Competitor details are asked for at the first sign-up (P1)

Given an account with no competitor details,
When its holder starts a competition sign-up,
Then they are asked for the competitor details before choosing a division, and return to the sign-up once those are saved,
And `profileComplete` and the eligibility rules are unchanged.

**Owns**: T4 `sign-up-page.integration.test.tsx` (the step); T2 `AccountIT` (`profileComplete` reads competitor details).

### `#7005` — _Withdrawn 2026-11-29_

Protected competitor accounts created before this feature; none exist.

### User Story 2 — Orders placed while signed in (built)

### `#7006` — Checkout is prefilled for a signed-in holder (P1)

Given a signed-in account holder at checkout,
When the checkout form opens,
Then their name and account email are filled in, and the email cannot be changed.

**Owns**: T4 `basket-checkout.integration.test.tsx` (`given a signed-in account holder…`).

### `#7007` — A signed-in order belongs to the account from creation (P1)

Given a signed-in account holder,
When they place an order (`POST /api/v1/order` with an account token),
Then the order stores their `accountId` and their account's email, whatever the body says, paid or not,
And a token that is present but no longer valid answers 401 and the organiser's 403; neither creates anything.

**Owns**: T2 `AccountOrderIT`.

### `#7008` — The orders section lists linked orders, newest first (P1)

Given an account with orders,
When its holder opens Orders (`GET /api/v1/account/orders`),
Then every linked order shows newest first with its number, date, items, total and status, and an unpaid order within its hold offers "Return to payment" (`POST /api/v1/account/orders/{id}/checkout`, the same Stripe page).

**Owns**: T2 `AccountOrderIT`; T4 `account-orders-page.integration.test.tsx`.

### `#7009` — A linked order opens with its full details (P1)

**Owns**: T2 `AccountOrderIT`; T4 `account-orders-page.integration.test.tsx`; T0 `order.pact.test.ts`.

### `#7010` — Another person's order answers as if it did not exist (P1)

Given an order linked to another account, a guest order under an email that is not the account's verified email, or an unknown id,
When an account holder asks for it or for its payment page,
Then the answer is the same 404 `urn:bjjeire:not-found`, and no guest read or resume of an order exists any more (FR-014).

**Owns**: T2 `AccountOrderIT`.

### `#7011` — Guest checkout is unchanged; the return page shows number and state only (P1)

Given a visitor who is not signed in,
When they buy merch,
Then checkout works with no sign-in step,
And the page Stripe returns to (`/shop/checkout/complete?session_id=…`, `GET /api/v1/order/checkout-status`) shows only the order number and `AWAITING_PAYMENT`, `CONFIRMED` or `NOT_PAID`, with "View your order"; an unknown session or one older than 24 hours answers 404.

**Owns**: T2 `AccountOrderIT`; T4 `checkout-complete-page.integration.test.tsx` and `basket-checkout.integration.test.tsx`.

### User Story 3 — Guest orders by verified email

### `#7012` — Guest orders appear under the verified email (P1)

Given guest orders placed with an email address, some before the account existed,
When the holder of a saved account whose token's `email` claim is that address lists or opens their orders (`GET /api/v1/account/orders`, `/{id}`),
Then those orders are listed and open, as orders placed signed in do, with no claim step; released orders and other emails' guest orders do not.

**Owns**: T2 `GuestOrderLinkIT`. T6 `bjjeire-tests/specs/features/accounts.md` (the seeded guest order `BJE-20260110-GUEST1`).

### `#7013` — No verified email, no guest orders (P1)

Given an account whose token carries no `email` claim,
When its holder opens Orders,
Then only orders placed signed in are listed, `GET /api/v1/account/me` answers `emailVerified: false` with no email, the stored email is removed,
And `/account/orders` tells them to sign in again with their email address to see guest orders.

**Owns**: T2 `GuestOrderLinkIT` (API); T4 `account-orders-page.integration.test.tsx` (the notice).

### `#7014` — Email matching ignores case and surrounding spaces only (P1)

Given a token email ` NEW.Person@Example.ie ` and guest orders under `new.person@example.ie`, `New.Person@EXAMPLE.IE`, `newperson@example.ie` and `new.person+x@example.ie`,
When the holder lists their orders,
Then the first two are listed and the others are not; the account's email is stored as `new.person@example.ie`.

**Owns**: T2 `GuestOrderLinkIT`.

### `#7015` — Guest orders follow the verified email (P1)

Given an account with an order placed signed in, and guest orders under its old and its new email,
When the holder signs in with a token whose `email` claim is the new address,
Then the owned order and the new email's guest orders are listed and open, the old email's are not, and the stored email is the new one.

**Owns**: T2 `GuestOrderLinkIT`.

### User Story 4 — Sign-in by email code

### `#7016` — Sign in with an email and a code (P1)

Given a visitor with or without an account,
When they choose "Sign in or create an account", enter their email and then the code sent to it in the account tenant's popup,
Then they are signed in on the page they were on; a new address gets an account, and the Details page asks for a name to finish it,
And the sign-in explains the code and never asks for a password; no API route or schema mentions one (FR-009).

The code itself is the account tenant's hosted page (research R2). This repository proves the SPA side and the absence of any password path.

**Owns**: T4 `account-page.integration.test.tsx` (`Sign-in by email code (#7016)`). Guard: T2 `OpenApiContractIT.shouldOfferNoPasswordRouteOrField`. T6 `bjjeire-tests/specs/features/accounts.md` against the local sign-in.

### `#7017` — Wrong, expired or reused codes are refused (P1)

Given a code was sent,
When it is wrong, more than 10 minutes old or already used,
Then the account tenant refuses it with a way to send a new one, and slows repeated wrong codes.

All of it is the account tenant's built-in email one-time passcode (research R2); no code is made or checked by BJJ Éire.

**Owns**: the tenant's configuration (terraform, tasks.md T005), checked in preview by `docs/account-operations.md` § "Email-code sign-in". Not automated here.

### `#7018` — Every order mail leads back to the order (P1)

Given an order mail of any kind,
When the shopper follows its "View your order" link (`<site>/account/orders/{id}`),
Then signed out they are asked to sign in first and the order opens on that address after it;
And signed in with another email, the page says the order is not in this account, names the email signed in, and offers "Sign in with another email", which signs out and brings the sign-in back on the same address.

**Owns**: T2 order mail ITs (`AccountOrderIT`, `OrderWebhookIT`, `OrderAdminIT`: every mail links to `/account/orders/{id}`); T4 `account-orders-page.integration.test.tsx` (`Order mail links (#7018)`). T6 `bjjeire-tests/specs/features/accounts.md`.

### `#7019` — _Withdrawn 2026-11-29_

Kept password sign-in for existing accounts; none exist.

### `#7020` — _Withdrawn 2026-11-29_

Kept secret links in mails sent before this feature; none were sent.

### User Story 5 — Deletion and inactivity

### `#7021` — The holder is told what deletion erases and keeps (P1)

**Owns**: T4 `src/bjjeire-app/src/pages/__tests__/profile-page.integration.test.tsx` (`given a signed-in account holder, when they choose to delete their account…`). T6 planned.

### `#7022` — Deletion erases the account and refuses earlier sessions (P1)

**Owns**: T2 `AccountDeletionIT` (`shouldEraseTheAccountRefuseEarlierSessionsAndRecordTheDeletionAsTheHoldersOwn`). T6 planned.

### `#7023` — Deletion releases every linked order (P1)

**Owns**: T2 `order/OrderReleaseIT`.

### `#7024` — A released order never appears in an account again (P1)

**Owns**: T2 `order/OrderReleaseIT`. T6 planned.

### `#7025` — A released order is still fulfilled by the organiser (P1)

**Owns**: T2 `order/OrderReleaseIT`.

### `#7026` — A released order keeps its retention (P1)

**Owns**: T2 `order/OrderReleaseIT`.

### `#7027` — An open sign-up blocks deletion; an open order does not (P1)

**Owns**: T2 `AccountDeletionIT` (the open sign-up) and `order/OrderReleaseIT` (the open order).

### `#7033` — Inactive accounts are warned after 3 years (P1)

**Owns**: T2 `AccountInactivitySweepIT` with the fixed clock.

### `#7034` — Warned accounts are deleted 30 days later (P1)

**Owns**: T2 `AccountInactivitySweepIT` with the fixed clock.

### User Story 6 — Data export (built)

### `#7028` — Download my data (P3)

Given a signed-in account holder,
When they choose "Download my data",
Then they receive one JSON file, `bjjeire-account-data.json`, with their basic details, competitor details, every competition sign-up with its payment, refund and medal, and every linked order with its items, amounts, delivery details and status.

**Owns**: T2 `AccountExportIT` (content, headers, audit, hourly limit, before the first save, refusals). T4 `profile-page.integration.test.tsx` owns the button saving the file and the limit message. T6 smoke planned in `bjjeire-tests/specs/features/accounts.md`.

### `#7029` — The export holds nobody else's data (P3)

Given the export,
When it is produced,
Then it contains no other competitor's name or sign-up, no other account's, released or other email's order, no organiser name or note, and no payment provider id; BJJ Éire holds no card details.

**Owns**: T2 `AccountExportIT`.

### User Story 7 — Organiser account tools (built)

### `#7030` — The organiser finds an account by exact email (P2)

Given the organiser is signed in,
When they search `/admin/accounts` by an email address,
Then they see the account with that verified email, if any: its basic details, competitor details, competition sign-ups and linked orders,
And a partial email or a name lists no account.

**Owns**: T2 `AccountAdminIT` (lookup, normalisation, partial email). T4 `admin-accounts.integration.test.tsx` for the page. T6 planned.

### `#7031` — The organiser deletes an account with the self-service rules (P2)

Given the organiser has found an account,
When they delete it and confirm,
Then the result is that of self-service deletion (`#7022`–`#7027`), including the refusal while a sign-up is open,
And the deletion is recorded with the actor `ORGANISER`.

**Owns**: T2 `AccountAdminIT`. T4 `admin-accounts.integration.test.tsx` for the confirmation and the blocked message. T6 planned.

### `#7032` — Only the organiser reaches the account tools (P2)

Given an account holder, a visitor, or anyone without the organiser's sign-in,
When they try the account search or delete an account,
Then they are refused (403 with a token, 401 without),
And the organiser's screen and routes offer no way to change an account's details.

**Owns**: T2 `AccountAdminIT` (refusals, no PUT, PATCH or POST). T4 `admin-accounts.integration.test.tsx` (sign-in first, no edit control).

## Executable contract

Served routes: [contract.yaml](contract.yaml). Planned routes stay in
[specs/004-accounts-order-history/contracts/contract.yaml](../../004-accounts-order-history/contracts/contract.yaml).
Test map: [traceability.md](traceability.md).
