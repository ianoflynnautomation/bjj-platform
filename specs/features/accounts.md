# Feature: Accounts and order history

**Status**: In progress. User Stories 1 (one account for competitions and the shop), 2 (orders placed while signed in) 3 (guest orders by verified email), 4 (email-code sign-in; the code checks themselves, `#7017`, wait for the account tenant and a preview check), 5 (deletion, released orders and inactivity), 6 (data export) and 7 (organiser account tools) are shipped.
**Design record**: [../004-accounts-order-history/](../004-accounts-order-history/spec.md)
**Decision**: [ADR-0019](../../docs/adr/0019-one-account-orders-read-through-it.md) (amends ADR-0012 and ADR-0016, supersedes ADR-0018)
**Database**: [account.md](../database-contracts/account.md), [merch-order.md](../database-contracts/merch-order.md)
**API package**: `com.bjjeire.api.account` (eligibility moved to `com.bjjeire.api.registration`)
**API**: `/api/v1/account/me` (`GET`, `PUT`, `DELETE`), `/api/v1/account/me/competitions`, `/api/v1/account/orders` (`GET`, `/{id}`, `POST /{id}/checkout`); checkout `POST /api/v1/order` takes an account token; `GET /api/v1/order/checkout-status`; local development only, `POST /api/v1/local-sign-in/account` (ADR-0014); the organiser's `GET /api/v1/account/admin?email=` and `DELETE /api/v1/account/admin/{id}` (writer scope)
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

## User Story 5 — Deleting an account erases the person, keeps the accounting records, and never brings orders back (P1)

An account holder deletes their account. Their account and personal details
are erased at once. The orders the law requires BJJ Éire to keep are kept,
belong to nobody, and are seen only by the organiser until their retention
ends. An account nobody signs in to for 3 years is warned, then deleted the
same way.

**Independent Test**: with an account that has a paid, undispatched order and
an older dispatched one, delete the account. The account is gone and sign-in
starts a new account. The organiser still sees both orders, marked released,
and can dispatch the open one, which mails the shopper. Create a new account
with the same email: no order appears.

**Acceptance Scenarios**:

1. Given a signed-in account holder, when they choose to delete their account, then before confirming they are told that their account, details and competitor details are erased now; that their orders are kept for six years after payment because the law requires accounting records, are no longer linked to them, and will not reappear if they sign up again; and that any order not yet dispatched will still be sent to them (`#7021`)
2. Given an account holder confirms deletion, when it completes, then their account, basic details and competitor details are erased, they are signed out, and earlier sessions are refused (`#7022`)
3. Given an account with linked orders, guest orders under its verified email, or both, when it is deleted, then every one of those orders becomes a released order: kept with its accounting and delivery records, belonging to no account, and visible only to the organiser (`#7023`)
4. Given released orders placed with an email address, when anyone later creates an account or signs in with that address, then none of the released orders appear in that account; guest orders placed with that address after the deletion do (`#7024`)
5. Given a released order that was paid but not dispatched, when the organiser dispatches, cancels or refunds it, then it is handled as any other order, and the shopper is emailed at the order's email address, with no account link (`#7025`)
6. Given a released order, when its retention period ends (six years after payment), then it is deleted with the rest of its personal data, as any other order (`#7026`)
7. Given a competition sign-up awaiting payment or confirmed in a competition that has not finished, when its holder asks to delete their account, then deletion is refused and they are told to cancel the sign-up first; an open merch order never blocks deletion (`#7027`)
8. Given an account nobody has signed in to for 3 years, with no open competition sign-up and no paid order still to dispatch, when that point is reached, then its holder is mailed that the account will be deleted in 30 days unless they sign in; signing in at any time before then keeps the account and restarts the 3 years (`#7033`)
9. Given the 30 days have passed with no sign-in, when the account is deleted, then the result is the same as self-service deletion, recorded as automatic; an account with an open competition sign-up or an undispatched paid order is not warned or deleted until that closes (`#7034`)

How it behaves:

- **The dialog.** "Delete my account" on Details opens a confirmation that lists: "Your account, your details and your competitor details are erased now.", "Your merch orders are kept for six years after payment, because the law requires us to keep accounting records. They will no longer be linked to you.", "Kept orders will not come back if you make a new account, even with the same email address." and "Any order not yet dispatched will still be sent to you, and we will still email you about it.", after the competition line about podiums. "Yes, delete my account" deletes; "Keep my account" closes it.
- **Refused.** With an open sign-up, `DELETE /api/v1/account/me` answers 409 `urn:bjjeire:account-deletion-blocked` and the page says "You have a sign-up that is awaiting payment or confirmed. Cancel it before deleting your account." The holder stays signed in and nothing is erased or released.
- **One path.** The holder, the organiser (User Story 7) and the inactivity sweep delete the same way ([account.md](../database-contracts/account.md) § Account deletion): each feature's blocker is asked, `AccountDeleting` anonymises sign-ups and releases orders while the account can still be read, then the identity is revoked, the account removed and the tenant identity deleted. Without the holder's token, the tenant identity is found by the `oid` stored at the last sign-in.
- **Released orders.** Linked orders, by owner or by the email the sign-in last vouched for, get `releasedAt` and lose `accountId` ([merch-order.md](../database-contracts/merch-order.md) § Release). Everything else on the order stays, retention included. The organiser's orders list marks them "Released: the account was deleted. Kept for accounting; mails carry no account link." Their mails end without "View your order".
- **Records.** The audit log gets `AccountDeleted` (actor `SELF`, `ORGANISER` or `INACTIVITY`) and `AccountOrdersReleased` (the account id, the order ids, the count). Neither holds the email, name or sign-in subject (FR-026). `DeletedAccount.deletedBy` says who deleted.
- **Inactivity.** Every account request, and every save, counts as a sign-in: `lastSignInAt` is written at most once a day, and a sign-in clears a warning. A daily sweep (03:30 UTC) mails "Your BJJ Éire account will be deleted in 30 days" to an account not signed in to for 3 calendar years, naming the date and linking to `<site>/account`, then deletes it as `INACTIVITY` once the warning is 30 days old. An open sign-up blocks both steps; a paid order not yet dispatched (status `CONFIRMED`, owned or under the email) blocks the sweep only. An account with no verified email is marked warned without a mail, and logged. While both features are off the sweep does nothing, because the holder could not sign in to keep the account.

## User Story 6 — Download everything BJJ Éire holds about you (P3)

An account holder downloads a copy of their data: their details, competitor
details, competition sign-ups and results, and their orders.

**Independent Test**: with an account that has sign-ups and orders, choose
"Download my data". The file holds every item the account shows, in a common
machine-readable format, and nothing about anyone else.

**Acceptance Scenarios**:

1. Given a signed-in account holder, when they choose "Download my data", then they receive one file in a common machine-readable format, with their basic details, competitor details, every competition sign-up with its payment, refund and medal, and every linked order with its items, amounts, delivery details and status (`#7028`)
2. Given the export, when it is produced, then it contains nothing about any other person: no other competitor's name in a division, no organiser notes, and no payment card details, which BJJ Éire never holds (`#7029`)

How it behaves:

- **Where.** "Download my data" sits in the account's Account section, beside "Sign out" and "Delete my account", while the account is reachable (either flag on). While the file is prepared the button reads "Preparing your data...". The browser saves `bjjeire-account-data.json` exactly as the API sent it.
- **The file.** `GET /api/v1/account/me/export` answers JSON as an attachment named `bjjeire-account-data.json`, never cached (`Cache-Control: no-store`). It holds `exportedAt`; `account` (email, names, created, last signed in, and a pending inactivity warning); `competitorDetails`; `competitionSignUps`, newest first, each with competition name and date, division, status, the public display name, academy and affiliation, consent times, cancellation time and who cancelled, payment (amount, currency, status, paid at), refund (amount, status, asked and completed) and the medal it won; and `orders`, newest first, each with number, status, created, lines (product, kind, size, quantity, unit price), items, delivery and total, currency, email, delivery address, paid, expired, dispatch (when and tracking reference) and refund. A field with no value is left out. Every section is exported whatever the flags, because the data is held either way.
- **Which orders.** The linked orders, by the same rule as the orders section: placed signed in, or guest orders under the email the sign-in vouches for now; never a released order, another account's, or another email's.
- **Nothing about anyone else.** No other sign-up of the division or its podium, no account id, sign-in issuer, subject or tenant id, no Stripe session, payment, refund id or checkout page, no client address, no organiser name on a dispatch, refund or result, and no refund failure note. BJJ Éire holds no card details.
- **Before the first save.** Nothing is stored yet: the file holds the sign-in email and empty lists, and nothing is recorded.
- **Records and limit.** Each export is recorded as `AccountDataExported`, actor `SELF`, with the account id only (FR-026). Five exports an hour per account (requests sent at the same moment may pass a few more): past that the API answers 429 `urn:bjjeire:rate-limit-exceeded` with `Retry-After`, and the page says "You have downloaded your data several times in the last hour. Please try again later." Any other failure says "Your data could not be downloaded. Please try again."

## User Story 7 — The organiser handles account requests that arrive by email (P2)

A person writes to BJJ Éire asking what it holds about them, or asking to be
deleted. The organiser finds their account by email, sees what it holds, and
deletes it if asked, with exactly the same result as if the person had done it
themselves. The organiser can look, and delete; they cannot change an account's
details, which belong to its holder.

**Independent Test**: as the organiser, search `/admin/accounts` for an
account's email. Its details, sign-ups and linked orders show. Delete it: the
account is gone, and its orders are released exactly as in User Story 5. Sign
in as an account holder: there is no way into this screen.

**Acceptance Scenarios**:

1. Given the organiser is signed in, when they search by an email address, then they see the account with that verified email, if any: its basic details, competitor details, competition sign-ups and linked orders; and no search by partial email or name lists other accounts (`#7030`)
2. Given the organiser has found an account, when they delete it and confirm, then the result is the same as self-service deletion (`#7022`–`#7027`), including the refusal while a competition sign-up is open; and the deletion is recorded as made by the organiser (`#7031`)
3. Given an account holder, a visitor, or anyone without the organiser's sign-in, when they try to reach the account search or delete an account, then they are refused; and the organiser's screen offers no way to change an account's details (`#7032`)

How it behaves:

- **Where.** `/admin/accounts` is the admin area's Accounts tab ([admin.md](admin.md), `#8005`), shown while BJJ Éire competitions or merch is on, after the organiser's sign-in. It is not in the site navigation.
- **Search.** One field, "Email address", and "Find account". The address is trimmed and lower-cased, then matched whole against the account's verified email (`GET /api/v1/account/admin?email=`): "aoife" or "example.test" finds nothing, and the page says "No account has this email address. Check the whole address: a part of one finds nothing." There is no list of accounts to browse. An empty search asks nothing and clears the last answer. Should two sign-in identities hold one email, the one signed in to most recently is shown.
- **What shows.** Account: email, name, created, last signed in. Competitor details: date of birth, gender, belt, nationality, academy, affiliation, phone, address (a value never given reads "Not given"), or "No competitor details given." Competition sign-ups: competition, date and status (awaiting payment, confirmed, cancelled, expired). Merch orders: the linked orders as the holder's own list has them (placed signed in, or guest orders under the verified email; never released ones), with number, date, total and status. A line says "Only the account holder can change these details. You can delete the account on their request." There is no form field or save control for the account. Looking an account up is not audited; the answer is not kept once the page closes.
- **Delete.** "Delete account" opens a confirmation, focused as it opens, that lists what is erased now, that merch orders are kept six years for accounting, linked to no account and seen only by the organiser, and that undispatched paid orders are still sent. "Delete the account" calls `DELETE /api/v1/account/admin/{id}`: the User Story 5 path with the actor `ORGANISER`, so `DeletedAccount.deletedBy` and the audit entries say `ORGANISER`. The page then says "The account is deleted. Its orders are kept for accounting." "Keep the account" closes it and puts focus back on "Delete account". An undispatched paid order does not block it.
- **Refused.** With an open sign-up the API answers 409 `urn:bjjeire:account-deletion-blocked` and the page says "This account has a competition sign-up that is awaiting payment or confirmed. Cancel the sign-up before deleting the account." Nothing is erased or released.
- **Who.** Both routes need the organiser's writer scope; their rule comes before the account holder's `/api/v1/account/**` rule. An account token, whatever it carries, and a workforce token without the writer scope get 403; no token gets 401. PUT, PATCH and POST under `/api/v1/account/admin` answer 405. A missing `email` answers 400 with the field `Email`.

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
- **FR-015**: Every order mail links to the order in the account, which opens after sign-in, except mails about a released order. Built.
- **FR-016**: The holder is told before deletion what is erased, what is kept, why, for how long, and that kept orders never return. Built.
- **FR-017**: Deletion erases the account and its details at once, signs the holder out and refuses earlier sessions. Built.
- **FR-018**, **FR-019**: Deletion releases every linked order, by owner or verified email; a released order never links again. Built.
- **FR-020**: A released order stays dispatchable, cancellable and refundable, mailed to its email. Built.
- **FR-021**: An open merch order never blocks deletion; an open sign-up still does. Built.
- **FR-022**: Deletion keeps the competitions anonymisation. Built (unchanged).
- **FR-026**: Each deletion, release and data export is audited with ids and counts only. Built.
- **FR-027**: Order retention is unchanged, released orders included. Built.
- **FR-031**: Inactive accounts are warned after 3 years and deleted 30 days later, skipping open sign-ups and undispatched paid orders. Built.
- **FR-005**: Competition sign-up rules are unchanged. Built.
- **FR-006**: An account grants nothing the organiser's sign-in grants. Unchanged from ADR-0012.
- **FR-028**: The organiser finds an account by its exact email and sees its details, competitor details, sign-ups and linked orders. Built.
- **FR-029**: The organiser deletes an account on request with the self-service rules, recorded as the organiser's. Built.
- **FR-030**: The organiser cannot change an account's details, and only the organiser may search accounts. Built.
- **FR-023**: The holder downloads, at any time, one JSON file with all the personal data the account area shows. Built.
- **FR-024**: The export contains nothing about any other person. Built.
- The rest of the design record's requirements are not built.
