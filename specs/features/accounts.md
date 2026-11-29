# Feature: Accounts and order history

**Status**: In progress. User Story 1 (one account for competitions and the shop) is shipped. User Stories 2–7 (orders in the account, guest orders by verified email, email-code sign-in, deletion and inactivity, organiser tools, data export) are designed in [specs/004-accounts-order-history/](../004-accounts-order-history/spec.md) and not built.
**Design record**: [../004-accounts-order-history/](../004-accounts-order-history/spec.md)
**Decision**: [ADR-0019](../../docs/adr/0019-one-account-orders-read-through-it.md) (amends ADR-0012 and ADR-0016, supersedes ADR-0018)
**Database**: [account.md](../database-contracts/account.md)
**API package**: `com.bjjeire.api.account` (eligibility moved to `com.bjjeire.api.registration`)
**API**: `/api/v1/account/me` (`GET`, `PUT`, `DELETE`), `/api/v1/account/me/competitions`; local development only, `POST /api/v1/local-sign-in/account` (ADR-0014)
**SPA**: `src/bjjeire-app/src/features/account`; routes `/account/profile`, `/account/signups`, `/account/orders`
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

## User Stories 2–7

Not built. See [specs/004-accounts-order-history/spec.md](../004-accounts-order-history/spec.md).
Until User Story 2 ships, guest orders are read with the order key of
[shop.md](shop.md) (ADR-0018, superseded by ADR-0019).

## Requirements

- **FR-001**: One kind of account for members of the public, reachable while either BJJ Éire competitions or merch is on, unreachable while both are off. Built.
- **FR-002**: An account needs only basic details; competitor details are asked for at the first competition sign-up. Built.
- **FR-003**: The account shows details, sign-ups while competitions are on, and orders while merch is on. Built (the orders list is User Story 2).
- **FR-005**: Competition sign-up rules are unchanged. Built.
- **FR-006**: An account grants nothing the organiser's sign-in grants. Unchanged from ADR-0012.
- The rest of the design record's requirements are not built.
