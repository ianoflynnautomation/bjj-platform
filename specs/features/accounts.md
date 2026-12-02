# Feature: Accounts and order history

**Status**: In progress. User Stories 1 (one account for competitions and the shop), 2 (orders placed while signed in) 3 (guest orders by verified email) and 4 (email-code sign-in; the code checks themselves, `#7017`, wait for the account tenant and a preview check) are shipped. User Stories 5–7 (deletion and inactivity, organiser tools, data export) are designed in [specs/004-accounts-order-history/](../004-accounts-order-history/spec.md) and not built.
**Design record**: [../004-accounts-order-history/](../004-accounts-order-history/spec.md)
**Decision**: [ADR-0019](../../docs/adr/0019-one-account-orders-read-through-it.md) (amends ADR-0012 and ADR-0016, supersedes ADR-0018)
**Database**: [account.md](../database-contracts/account.md), [merch-order.md](../database-contracts/merch-order.md)
**API package**: `com.bjjeire.api.account` (eligibility moved to `com.bjjeire.api.registration`)
**API**: `/api/v1/account/me` (`GET`, `PUT`, `DELETE`), `/api/v1/account/me/competitions`, `/api/v1/account/orders` (`GET`, `/{id}`, `POST /{id}/checkout`); checkout `POST /api/v1/order` takes an account token; `GET /api/v1/order/checkout-status`; local development only, `POST /api/v1/local-sign-in/account` (ADR-0014)
**SPA**: `src/bjjeire-app/src/features/account`, `src/bjjeire-app/src/features/merch`; routes `/account/profile`, `/account/signups`, `/account/orders`, `/account/orders/:id`, `/shop/checkout/complete`
**Feature flags**: none of its own. The account exists while `BjjEireCompetitions` **or** `Merch` is on, both fail-closed. Its Sign-ups section follows `BjjEireCompetitions`, its Orders section `Merch`.
**Acceptance**: `bjjeire-tests/specs/features/accounts.md` (planned), `bjjeire-tests/tests/features/accounts/` (not written yet)
**Requirements**: `bjjeire/requirements` · accounts epic (`#7001`–`#7034`, provisional). Overlay: [specs/stc/accounts/](../stc/accounts/spec.md)

One person has one BJJ Éire account, for BJJ Éire competitions and merch.
Before this feature it was a competitor account; the competition sign-up,
results and deletion rules in [competitions.md](competitions.md) User Story
BE2 to BE5 still hold for it.

## User Story 1 — One account for competitions and the shop (P1)

A visitor sees one account entry point wherever BJJ Éire competitions or merch
is switched on. Creating an account asks only for a name; the competitor
details are asked for at the first competition sign-up.

**Independent Test**: with merch on and BJJ Éire competitions off, a visitor
sees the account entry point, creates an account with a name, and sees the
Details and Orders sections but no Sign-ups section. Switch competitions on:
Sign-ups appears, and the first sign-up asks for the competitor details before
the divisions.

**Acceptance Scenarios**:

1. Given BJJ Éire competitions or merch is on, when a visitor looks at the site navigation, then they see one account entry point; and with both off there is no entry point, no account page, and every account route answers as if it did not exist (`#7001`)
2. Given a signed-in account holder, when they open their account, then they see their details, a sign-ups section only while BJJ Éire competitions are on, and an orders section only while merch is on; and no visible text calls it a competitor account (`#7002`)
3. Given a visitor creating an account, when they finish, then they were asked only for basic details, and the account exists without any competitor details (`#7003`)
4. Given an account with no competitor details, when the account holder starts a competition sign-up, then they are asked for the competitor details before choosing a division, and return to the sign-up once those are saved; and the eligibility rules and the "profile complete" check are unchanged (`#7004`)
5. _Withdrawn 2026-11-29_: it protected competitor accounts created before this feature, and the site is not live (`#7005`)

How it behaves:

- **Entry point and gate.** The header shows one account icon, labelled "My account", while `BjjEireCompetitions` or `Merch` is on. With both off, `/account/*` redirects to the default page, and every `/api/v1/account/**` route answers 404 `urn:bjjeire:not-found` ("BJJ Éire accounts are not available.") before any token is read. Account routes are exempt from read-only mode, as the competition and merch routes are. Account tokens go to the account tenant while either flag is on.
- **Sections.** Every account page shows tabs: Details (`/account/profile`) always, Sign-ups (`/account/signups`) only with `BjjEireCompetitions`, Orders (`/account/orders`) only with `Merch`. A section whose flag is off is not shown, and its address redirects to the default page. In this release Orders says "Your merch orders will appear here."; the list comes with User Story 2.
- **Creating the account.** Before the first save the page says "Create your account", shows the sign-in email, and asks for first and last name only. `PUT /api/v1/account/me` with `firstName` and `lastName` (each required, at most 60 characters, stored trimmed) creates the account with no competitor details and `profileComplete: false`.
- **Competitor details.** Middle name, nationality, date of birth, gender, belt, academy, affiliation, phone and postal address, under `competitorDetails`, with the rules of [account.md](../database-contracts/account.md). The first competition sign-up that finds them missing (409 `urn:bjjeire:profile-incomplete`) shows "Your competitor details" in place of the divisions, prefilled with the account's names; saving them offers the divisions straight away. Once they exist, the Details page edits names and competitor details together while competitions are on, and says when they are not complete enough to sign up. A save that sends no `competitorDetails` keeps the stored ones, so a page that shows names only never erases them. Once the account is saved, while competitions are on and no competitor details exist yet, the Details page says they will be asked for at the first sign-up. Medals show on Details only while competitions are on.
- **Wording.** Nothing a visitor sees calls the account a competitor account: the page title is "My account | BJJ Éire", the sign-in says "Sign in to your account", and the delete warning says it removes "your account and your sign-in". "Competitor details" names only what a competition needs.
- **Start-up check.** Outside the `local` profile the API refuses to start while `BjjEireCompetitions` or `Merch` is on and `ACCOUNT_ISSUER_URI` is blank or the all-zero placeholder, so a deployed account can never refuse every sign-in silently.
- **Names.** The `competitor` package, routes, collections, authority and configuration became `account` (`/api/v1/account/me`, `/me/competitions` for what was `/me/history`, `Account` and `DeletedAccount`, `ROLE_ACCOUNT`, `bjjeire.account-auth`, `ACCOUNT_*` and `VITE_APP_ACCOUNT_*` variables). The old collections are dropped at start-up; nothing was live.

## User Story 2 — Orders placed while signed in are kept in the account (P1)

A signed-in account holder buys merch. Checkout already knows their name and
email, and the order appears in their account straight away. A visitor who is
not signed in buys exactly as before.

**Independent Test**: sign in, buy a product and pay in Stripe's test mode.
The order is in Orders, opens with its full details, and no other account can
read it. A second purchase from a signed-out browser asks for no sign-in.

**Acceptance Scenarios**:

1. Given a signed-in account holder at checkout, when the checkout form opens, then their name and verified email are filled in; and they can change the name but not the email, which is the account's (`#7006`)
2. Given a signed-in account holder, when they place an order, then the order belongs to their account from the moment it is created, whether or not it is ever paid (`#7007`)
3. Given an account with orders, when the account holder opens the orders section, then they see every linked order, newest first, with its number, date, items, total and status; an order still awaiting payment offers a way back to the same payment page while its hold lasts (`#7008`)
4. Given a linked order, when the account holder opens it, then they see its items, sizes, amount paid, delivery details, status, tracking reference and any refund (`#7009`)
5. Given an order linked to another account, or a guest order under an email that is not the account's verified email, when an account holder asks for it by any means, then it is refused exactly as an order that does not exist would be (`#7010`)
6. Given a visitor who is not signed in, when they buy merch, then checkout works as before, with no sign-in step and no account needed; and after paying, the page they return to shows the order number and whether payment is confirmed, with no personal details, and offers "View your order" (`#7011`)

How it behaves:

- **Checkout.** Signed in, the checkout form starts with the account's name and its email, which is read-only ("The email of your account. Sign out to use another one."), and says the order will be kept in the account. The order request carries the account token, so the API records the account and uses the token's verified email whatever the form sends. A token that is present but no longer valid is refused (401), and the organiser's token is refused (403): neither is ever treated as a guest. A sign-in that cannot produce a token checks out as a guest with the email shown. An account not saved yet has nothing to keep the order in: checkout still uses the sign-in email, read-only, but says the account is not finished and the order is not kept in it yet; the order has no account link and appears in the account by that email (User Story 3). A token with no `email` claim (a misconfigured tenant, research R3) still makes the order the account's by id; its receipt then goes to the email typed at checkout. `/account/orders` loads every page of the account's orders, 100 at a time.
- **Orders.** `/account/orders` lists the account's orders, newest first: number, date placed, items, item count, total and status, each linking to `/account/orders/{id}`. An unpaid order within its hold shows "Return to payment", which opens the same Stripe page (`POST /api/v1/account/orders/{id}/checkout`; `hold-expired` and `payment-received` are explained). The order page shows the status message, items, amounts, delivery address, tracking and refund. Any order not linked to the account reads "This order is not in this account", the same as an unknown one.
- **No order key.** `GET /api/v1/order/{id}`, the guest `POST /api/v1/order/{id}/checkout`, `X-Order-Key` and `/shop/orders/:id` are gone (ADR-0019, `#6011` withdrawn). Stripe returns the shopper to `/shop/checkout/complete?session_id=…`; that page asks `GET /api/v1/order/checkout-status` every 2 seconds for up to a minute and shows only the order number and "being confirmed", "confirmed" or "not paid". An unknown session, or one more than 24 hours old, reads as "We could not find this checkout". Confirmed, it empties the basket. "View your order" leads to the account's orders.
- **Returning to payment as a guest.** The tab that started a checkout keeps its Stripe page, order number and hold time in session storage; the basket offers "Return to payment" until the hold ends, and Stripe's cancel address brings the shopper back to the basket.
- **Mails.** Every order mail (confirmation, dispatch, cancellation, refund) ends with "View your order: <site>/account/orders/{id}" and "Sign in with this email address to see it." No mail carries a key.
- **Test data.** `shopper@acceptance.bjjeire.test` owns one confirmed order, `BJE-20260121-ACCNT1`, seeded paid in `seeder/data-test/orders/`.

## User Story 3 — Past guest orders appear once the shopper signs in with that email (P1)

Someone who bought as a guest later creates an account, or signs in, with the
same email address. Their guest orders are already in the account. There is
nothing to claim and no order number or key to type.

**Independent Test**: buy as a guest with an email address. Sign in with that
address and save the account: the guest order is in Orders. Sign in with a
different address: the order is not there.

**Acceptance Scenarios**:

1. Given guest orders placed with an email address, when someone signs in to an account whose verified email is that address, then those orders appear in the account's orders section with no further step, including orders placed before the account existed (`#7012`)
2. Given an account whose email the sign-in service has not verified, when its holder opens the orders section, then no guest order appears, only orders placed while signed in; and they are told how to verify the email to see guest orders (`#7013`)
3. Given email addresses that differ only in letter case or surrounding spaces, when guest orders are matched to an account, then they match; addresses that differ in any other way, including dots or `+` tags, do not (`#7014`)
4. Given an account holder who changes their account's verified email, when they open the orders section, then orders placed while signed in are still there, guest orders under the old email no longer are, and guest orders under the new email are (`#7015`)

How it behaves:

- **Linked orders.** An account's orders are those it placed signed in (`accountId` is the account's) and guest orders (no `accountId`, no `releasedAt`) whose email equals the account's email. The match is made when the orders are read, so nothing is copied or claimed, and a guest order placed after the account was created appears as well. `GET /api/v1/account/orders` and `GET /api/v1/account/orders/{id}` use the same rule, so a guest order under the account's email opens and can be paid again exactly like an owned one. The account must have been saved: before the first save there is no account and the list is empty.
- **Verified email.** The account's email is only ever the sign-in token's `email` claim, lower-cased and trimmed (research R3). Every call to `GET /api/v1/account/me` and to the orders routes brings the stored email up to the claim, so after the sign-in service verifies a new address, guest orders follow it. The local sign-in (ADR-0014) issues the claim directly, so it counts as verified there.
- **No email claim.** A token without one gives `email` absent and `emailVerified: false` on `GET /api/v1/account/me`, and the stored email is removed. Only orders placed signed in are listed, and `/account/orders` says: "Your sign-in did not confirm your email address, so orders you placed without signing in are not shown here. Sign out, then sign in again with your email address to see them."
- **Matching.** Orders store their email lower-cased and trimmed at checkout (checkout refuses an address with spaces in it), and the account's email is stored the same way, so the comparison is plain equality: letter case and surrounding spaces are ignored, and dots and `+` tags count.
- **Released orders** (User Story 5) never link, whatever the email.
- **Index.** `ix_order_guest_email_created` (`email`, `createdAt` descending) serves the guest half of the rule. It is not partial: MongoDB's partial filters cannot say "field absent", so the query checks `accountId` and `releasedAt` on the few orders one email holds.
- **Test data.** `shopper@acceptance.bjjeire.test` also has one paid guest order, `BJE-20260110-GUEST1`, placed before the account existed, with no `accountId`. It appears in the shopper's orders.

## User Story 4 — Sign in with a code sent to your email, and every order mail leads back to the order (P1)

A person signs in by entering their email address and the one-time code sent
to it. There are no passwords anywhere. A guest who has never made an account
uses the same step to see their orders: the code proves the email, and the
account is created as they sign in.

**Independent Test**: in a fresh browser, open the "View your order" link of an
order mail, sign in with the order's email, and see that order. Sign in with
another email instead: the page says the order is not in this account and
offers to sign in with another email.

**Acceptance Scenarios**:

1. Given a visitor with or without an account, when they choose to sign in, enter their email address and then the code sent to it, then they are signed in; if no account existed for that address, one is created with that verified email and they are asked for their name (`#7016`)
2. Given a code was sent, when it is wrong, expired (after 10 minutes) or already used, then sign-in is refused with a message saying so and a way to send a new code; repeated wrong codes are slowed down so a code cannot be guessed (`#7017`)
3. Given an order mail of any kind, when the shopper follows its "View your order" link, then after signing in with the order's email they see that order; if they sign in with a different email, they are told the order is not in this account and how to sign in with the right one (`#7018`)

How it behaves:

- **Sign-in.** Signed out, every account page shows "Sign in to your account" with "Enter your email address and we send a code to it. Enter the code to sign in: there is no password. New here? Your account is created the first time you sign in, and your details, competition sign-ups and orders are kept in one place." and the button "Sign in or create an account". The button opens the account tenant's hosted pages (Entra External ID) in a popup, where the person enters the email and the code. The page stays where it was and loads once they are signed in. A new address lands on Details with "Create your account", which asks for a name only (`#7003`).
- **Codes.** Code length, the 10-minute expiry, single use and the slowing of wrong codes are the tenant's email one-time passcode (research R2). BJJ Éire makes and checks no code. The tenant and its email-code-only user flow are created in `bjjeire-terraform-azurerm-aks` (design record task T005, open), and checked in a preview environment before the flags are switched on in a cluster, as [docs/account-operations.md](../../docs/account-operations.md) describes.
- **No password.** No page, route or schema offers a password, a reset or a "forgot password" link (FR-009; competitions `#5011` withdrawn). The served OpenAPI document mentions no password.
- **Local stack.** The local sign-in (ADR-0014) takes a typed email and no code, and its token carries that email, so every other story can be tested without the tenant.
- **Order links.** Every order mail ends with "View your order: <site>/account/orders/{id}" (User Story 2). Opened signed out, that page shows the sign-in first, and after it the order on the same address. Opened while signed in with an email the order is not linked to, it says "This order is not in this account. Orders appear in the account signed in with the email they were placed with.", then "You are signed in as <email>. Sign in with the email the order was placed with to see it.", with "All my orders" and "Sign in with another email". The latter signs out of the tenant and shows the sign-in again on the same address. An unknown order reads the same, so the page never says whether an order exists (`#7010`). Signing out, or switching email this way, clears everything cached for the account, its orders and checkout's signed-in name and email included, so the next person to sign in on the page sees nothing of the previous one.

## User Stories 5–7

Not built. See [specs/004-accounts-order-history/spec.md](../004-accounts-order-history/spec.md).

## Requirements

- **FR-001**: One kind of account for members of the public, reachable while either BJJ Éire competitions or merch is on, unreachable while both are off. Built.
- **FR-002**: An account needs only basic details; competitor details are asked for at the first competition sign-up. Built.
- **FR-003**: The account shows details, sign-ups while competitions are on, and orders while merch is on. Built.
- **FR-011**: An order placed signed in belongs to the account from creation, with the account's verified email. Built.
- **FR-008**: Only a verified email links guest orders: the token's `email` claim, and none without it. Built.
- **FR-012**: The orders section lists orders placed signed in and guest orders under the verified email, ignoring letter case and surrounding spaces only; never released orders. Built.
- **FR-013**: The holder sees any linked order without a link or key, and learns nothing about any other order. Built.
- **FR-025**: Linking, listing and reading orders rely only on the token's identity and email claim, never on what the browser sends. Built.
- **FR-014**, **FR-014a**: No route or mail opens an order without sign-in; the return page shows the number and payment state only. Built.
- **FR-007**: Sign-in and account creation by email and a one-time code. Built in the SPA; the code's rules are the account tenant's, checked in preview (`#7017`).
- **FR-009**: Email code is the only sign-in; no password to create, reset or forget. Built.
- **FR-015**: Every order mail links to the order in the account, which opens after sign-in. Built (the released-order case comes with User Story 5).
- **FR-005**: Competition sign-up rules are unchanged. Built.
- **FR-006**: An account grants nothing the organiser's sign-in grants. Unchanged from ADR-0012.
- The rest of the design record's requirements are not built.
