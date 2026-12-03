# Feature Specification: BJJ Éire Accounts and Order History

**Feature Branch**: `004-accounts-order-history`

**Created**: 2026-11-29

**Status**: In progress. Phases 1–9 built (decisions, the rename, User Stories 1–7; `#7017` and T039 wait for the account tenant, T005); living spec: [specs/features/accounts.md](../features/accounts.md). Phase 10 (acceptance suite refactor) and Phase 11 (polish) open

**Input**: User description: "I think user profile should be able to see competitions and shop orders. The competition profile should maybe be user profile in which user can manage competitions and also see order history from merch purchases." Follow-up: "Whatever is the modern best practice to handle [claiming past guest orders and deleting an account]. No shortcuts or hacks to make it work. If a lot of refactor is needed this is fine. I want the best product."

## Terms

- **Account**: one person's sign-in to BJJ Éire. Today it is called a competitor account and exists only for BJJ Éire competitions. This feature makes it the single account for everything a member of the public does on the site: competitions and merch.
- **Account holder**: a person signed in to an account.
- **Basic details**: the account holder's name and verified email address. Every account has them.
- **Competitor details**: the details only a competition sign-up needs: nationality, date of birth, gender, belt, academy, affiliation, phone and postal address. Today these are the "competitor profile".
- **Verified email**: an email address the sign-in service has proved the person controls, by a code sent to it or by a sign-in provider that has itself proved it. An address someone only typed is not verified.
- **Linked order**: a merch order that belongs to an account, because it was placed while signed in, or because it was placed as a guest with the account's verified email.
- **Guest order**: a merch order placed without signing in, as today.
- **Released order**: an order that belonged to an account that was later deleted. It is kept for accounting, belongs to no account, and is never linked to an account again.
- **Organiser**: the BJJ Éire admin, as in the competitions and shop specs. Organiser sign-in is unchanged.

## Relationship to existing specs

This feature changes shipped behaviour in two living specs. Each change is restated as a requirement issue below.

- `specs/features/competitions.md`, User Story BE2:
  - the account stops being competitor-only (`#5006`, `#5012`, the account entry point in `#3014`/`#5038`);
  - the profile splits into basic and competitor details;
  - sign-in by email and password (`#5006`, `#5011` password reset) is replaced by sign-in by email code.
  - Sign-up rules (`#5013` onward), cancellation, refunds and results are unchanged.
- `specs/features/shop.md`, FR-016:
  - "a competitor account gives no extra shop features" is replaced: an account now keeps its orders;
  - guest checkout stays as it is;
  - FR-015 and `#6011` (reading an order from the link in its confirmation mail) are replaced: an order is read only from the account it is linked to.
- Decisions: this feature needs a new ADR. It amends ADR-0012 (the competitor role becomes the account role), ADR-0016 (checkout may carry a sign-in) and supersedes ADR-0018: the secret order link and its key are removed, and the account is the only way to read an order.

## Clarifications

### Session 2026-11-29

- Q: Should new accounts be email-code only, with passwords kept for existing accounts, or should passwords be removed for everyone? → A: Everyone signs in by email code only. The site is not live, so there are no existing accounts to protect; `#7005`, `#7019` and `#7020` are withdrawn.
- Q: Should the confirmation mail keep its secret link that opens an order without sign-in, or should every mail use only the account link? → A: Account link only. The order key and secret link are removed (ADR-0018 superseded); after payment the return page shows only the order number and payment status.
- Q: Should the organiser get a screen to find an account by email, see what it holds, and delete it on request? → A: Yes: find by exact email, view details, sign-ups and orders, and delete with the self-service rules. No editing of an account's details. Added as User Story 7 (`#7030`–`#7032`).
- Q: Should an account nobody signs in to for a long time be deleted automatically? → A: Yes. After 3 years without sign-in, a warning mail, then deletion 30 days later with the self-service rules, unless they sign in. Accounts with an open sign-up or undispatched order are skipped until it closes (`#7033`, `#7034`).

## User Scenarios & Testing _(mandatory)_

User stories are prioritized journeys. Each story is independently testable.

### User Story 1 - One account for competitions and the shop (Priority: P1)

A visitor sees one account entry point wherever either BJJ Éire competitions or merch is switched on.

- The account area has sections for the account holder's details, their competition sign-ups and their orders. A section appears only while its part of the site is on.
- Creating an account asks only for basic details. Competitor details are asked for when the person first signs up for a competition, not before.
- Nothing calls the account a "competitor account" any more. The competition sign-up still checks that the competitor details are complete.

**Why this priority**: every other story lives in this account area. It is also the change most likely to break what works today: the competition sign-up and the existing profile.

**Independent Test**: With merch on and BJJ Éire competitions off, a visitor sees the account entry point, creates an account with an email and a name, and sees the details and orders sections but no sign-ups section. Switch competitions on: the sign-ups section appears, and signing up for a competition asks for the competitor details first.

**Acceptance Scenarios** (one GitLab issue each, provisional ids `#7001` onward start a new accounts epic, matching `specs/stc/accounts/spec.md`. The epic stays on that file's **Requirements** line. `bjjeire-tests` records the same issue on `Covers:`):

1. **`#7001`**: **Given** BJJ Éire competitions or merch is on, **When** a visitor looks at the site navigation, **Then** they see one account entry point. **And** with both off there is no entry point, no account page, and every account route answers as if it did not exist.
2. **`#7002`**: **Given** a signed-in account holder, **When** they open their account, **Then** they see their details, a sign-ups section only while BJJ Éire competitions are on, and an orders section only while merch is on. **And** no visible text calls it a competitor account.
3. **`#7003`**: **Given** a visitor creating an account, **When** they finish, **Then** they were asked only for basic details, and the account exists without any competitor details.
4. **`#7004`**: **Given** an account with no competitor details, **When** the account holder starts a competition sign-up, **Then** they are asked for the competitor details before choosing a division, and return to the sign-up once those are saved. **And** the eligibility rules and the "profile complete" check are unchanged.
5. **`#7005`**: _Withdrawn 2026-11-29._ It protected competitor accounts created before this feature, and the site is not live, so there are none. The test dataset's seeded profile is moved to the new account shape instead.

---

### User Story 2 - Orders placed while signed in are kept in the account (Priority: P1)

A signed-in account holder buys merch. Checkout already knows their name and email, and the order appears in their account straight away.

- They can open any of their orders from the account: items, sizes, amount paid, delivery details, status, tracking reference and any refund.
- A visitor who is not signed in buys exactly as today, with no sign-in asked for or pushed.

**Why this priority**: this is the order history the owner asked for, and it needs no matching of email addresses: the order records who placed it.

**Independent Test**: Sign in, buy a product, and pay in the payment provider's test mode. The order appears in the account's orders section, opens with its full details, and is readable by no other account. A second purchase from a signed-out browser asks for no sign-in.

**Acceptance Scenarios**:

1. **`#7006`**: **Given** a signed-in account holder at checkout, **When** the checkout form opens, **Then** their name and verified email are filled in. **And** they can change the name but not the email, which is the account's.
2. **`#7007`**: **Given** a signed-in account holder, **When** they place an order, **Then** the order belongs to their account from the moment it is created, whether or not it is ever paid.
3. **`#7008`**: **Given** an account with orders, **When** the account holder opens the orders section, **Then** they see every linked order, newest first, with its number, date, items, total and status. An order still awaiting payment offers a way back to the same payment page while its hold lasts.
4. **`#7009`**: **Given** a linked order, **When** the account holder opens it, **Then** they see its items, sizes, amount paid, delivery details, status, tracking reference and any refund.
5. **`#7010`**: **Given** an order linked to another account, or a guest order with an email that is not the account's verified email, **When** an account holder asks for it by any means, **Then** it is refused exactly as an order that does not exist would be.
6. **`#7011`**: **Given** a visitor who is not signed in, **When** they buy merch, **Then** checkout works as today, with no sign-in step and no account needed. **And** after paying, the page they return to shows the order number and whether payment is confirmed, with no personal details, and offers "View your order", which asks for the email code.

---

### User Story 3 - Past guest orders appear once the shopper signs in with that email (Priority: P1)

Someone who bought as a guest later creates an account, or signs in, with the same email address. Their guest orders are already in the account. There is nothing to claim and no order number or key to type.

- This happens only for a verified email. Typing someone else's email at sign-up can never show their orders.
- If the account holder changes their account's email, the orders they placed while signed in stay. Guest orders follow the verified email.

**Why this priority**: most shoppers will buy as guests first. Without this, the order history is empty for the people most likely to want it, and support requests for lost confirmation mails continue.

**Independent Test**: Buy as a guest with an email address. Create an account with that address, proving it by code: the guest order is in the orders section. Create an account with a different address: the order is not there.

**Acceptance Scenarios**:

1. **`#7012`**: **Given** guest orders placed with an email address, **When** someone signs in to an account whose verified email is that address, **Then** those orders appear in the account's orders section with no further step, including orders placed before the account existed.
2. **`#7013`**: **Given** an account whose email the sign-in service has not verified, **When** its holder opens the orders section, **Then** no guest order appears, only orders placed while signed in. **And** they are told how to verify the email to see guest orders.
3. **`#7014`**: **Given** email addresses that differ only in letter case or surrounding spaces, **When** guest orders are matched to an account, **Then** they match. Addresses that differ in any other way, including dots or `+` tags, do not.
4. **`#7015`**: **Given** an account holder who changes their account's verified email, **When** they open the orders section, **Then** orders placed while signed in are still there, guest orders under the old email no longer are, and guest orders under the new email are.

---

### User Story 4 - Sign in with a code sent to your email, and every order mail leads back to the order (Priority: P1)

A person signs in by entering their email address and the one-time code sent to it. There are no passwords anywhere.

- A guest who has never made an account uses the same step to see their orders: the code proves the email, and the account is created as they sign in.
- Every order mail (confirmation, dispatch, cancellation, refund) carries a "View your order" link to the order in the account.

**Why this priority**: it makes Story 3 safe and simple, because the code is the email verification. It is the only way to sign in (FR-009), and since no mail carries a secret link any more (FR-014), it is also the only way a shopper reaches their order. A lost mail no longer means a lost order.

**Independent Test**: In a fresh browser, choose "Sign in", enter an email that has guest orders but no account, enter the code from the mail, and see those orders. Mark one dispatched as the organiser: its dispatch mail's link opens the order after sign-in.

**Acceptance Scenarios**:

1. **`#7016`**: **Given** a visitor with or without an account, **When** they choose to sign in, enter their email address and then the code sent to it, **Then** they are signed in. If no account existed for that address, one is created with that verified email and they are asked for their name.
2. **`#7017`**: **Given** a code was sent, **When** it is wrong, expired (after 10 minutes) or already used, **Then** sign-in is refused with a message saying so and a way to send a new code. Repeated wrong codes are slowed down so a code cannot be guessed.
3. **`#7018`**: **Given** an order mail of any kind, **When** the shopper follows its "View your order" link, **Then** after signing in with the order's email they see that order. If they sign in with a different email, they are told the order is not in this account and how to sign in with the right one.
4. **`#7019`**: _Withdrawn 2026-11-29._ It kept password sign-in for existing accounts. The site is not live, so every account signs in by email code only (FR-009).
5. **`#7020`**: _Withdrawn 2026-11-29._ It kept links in confirmation mails sent before this feature. None have been sent to real shoppers, and the secret link is removed (FR-014).

---

### User Story 5 - Deleting an account erases the person, keeps the accounts records, and never brings orders back (Priority: P1)

An account holder deletes their account. Their account and personal details are erased at once. The orders the law requires BJJ Éire to keep are kept, belong to nobody, and are seen only by the organiser until their retention ends.

- Before confirming, the account holder is told exactly what is erased, what is kept, why, and for how long.
- Signing up again later with the same email starts a new, empty account. Released orders never reappear in it.
- Orders paid but not yet dispatched are still dispatched, and the shopper is still emailed, because the sale is a contract.

**Why this priority**: the right to erasure is a legal duty, and an account that now holds order history needs a deletion rule for it before it ships.

**Independent Test**: With an account that has a paid, undispatched order and an older dispatched one, delete the account. The account is gone and sign-in starts a new account. The organiser still sees both orders, and can dispatch the open one, which mails the shopper. Create a new account with the same email: no order appears.

**Acceptance Scenarios**:

1. **`#7021`**: **Given** a signed-in account holder, **When** they choose to delete their account, **Then** before confirming they are told:
   - their account, details and competitor details are erased now;
   - their orders are kept for six years after payment because the law requires accounting records, are no longer linked to them, and will not reappear if they sign up again;
   - any order not yet dispatched will still be sent to them.
2. **`#7022`**: **Given** an account holder confirms deletion, **When** it completes, **Then** their account, basic details and competitor details are erased, they are signed out, and earlier sessions are refused, as for competitor accounts today.
3. **`#7023`**: **Given** an account with linked orders, guest orders under its verified email, or both, **When** it is deleted, **Then** every one of those orders becomes a released order: kept with its accounting and delivery records, belonging to no account, and visible only to the organiser.
4. **`#7024`**: **Given** released orders placed with an email address, **When** anyone later creates an account or signs in with that address, **Then** none of the released orders appear in that account. Guest orders placed with that address after the deletion do.
5. **`#7025`**: **Given** a released order that was paid but not dispatched, **When** the organiser dispatches, cancels or refunds it, **Then** it is handled as any other order, and the shopper is emailed at the order's email address. Those mails carry no account link.
6. **`#7026`**: **Given** a released order, **When** its retention period ends (six years after payment, as today), **Then** it is deleted with the rest of its personal data, as any other order.
7. **`#7027`**: **Given** a competition sign-up awaiting payment or confirmed in a competition that has not finished, **When** its holder asks to delete their account, **Then** deletion is refused and they are told to cancel the sign-up first, as today. An open merch order never blocks deletion.
8. **`#7033`**: **Given** an account nobody has signed in to for 3 years, with no open competition sign-up and no paid order still to dispatch, **When** that point is reached, **Then** its holder is mailed that the account will be deleted in 30 days unless they sign in. **And** signing in at any time before then keeps the account and restarts the 3 years.
9. **`#7034`**: **Given** the 30 days have passed with no sign-in, **When** the account is deleted, **Then** the result is the same as self-service deletion (`#7022`–`#7026`), and the deletion is recorded as automatic. An account with an open competition sign-up or an undispatched order is not warned or deleted until that closes.

---

### User Story 6 - Download everything BJJ Éire holds about you (Priority: P3)

An account holder downloads a copy of their data: their details, competitor details, competition sign-ups and results, and their orders.

**Why this priority**: the right of access and to data portability are legal rights the organiser can answer by hand today. Self-service makes the answer immediate and complete, but no other story depends on it.

**Independent Test**: With an account that has sign-ups and orders, choose "Download my data". The file holds every item the account shows, in a common machine-readable format, and nothing about anyone else.

**Acceptance Scenarios**:

1. **`#7028`**: **Given** a signed-in account holder, **When** they choose "Download my data", **Then** they receive one file in a common machine-readable format, with their basic details, competitor details, every competition sign-up with its payment, refund and medal, and every linked order with its items, amounts, delivery details and status.
2. **`#7029`**: **Given** the export, **When** it is produced, **Then** it contains nothing about any other person: no other competitor's name in a division, no organiser notes, and no payment card details, which BJJ Éire never holds.

---

### User Story 7 - The organiser handles account requests that arrive by email (Priority: P2)

A person writes to BJJ Éire asking what it holds about them, or asking to be deleted. The organiser finds their account by email, sees what it holds, and deletes it if asked, with exactly the same result as if the person had done it themselves.

- The organiser can look, and delete. They cannot change an account's details: those belong to the account holder.

**Why this priority**: erasure and access requests often arrive by email, not through the site. Without this, answering one means changing the database by hand, which is slow and easy to get wrong. It is P2 because self-service (Stories 5 and 6) answers most requests.

**Independent Test**: As the organiser, search for an account's email. Its details, sign-ups and linked orders show. Delete it: the account is gone, and its orders are released exactly as in Story 5. Sign in as an account holder: there is no way into this screen.

**Acceptance Scenarios**:

1. **`#7030`**: **Given** the organiser is signed in, **When** they search by an email address, **Then** they see the account with that verified email, if any: its basic details, competitor details, competition sign-ups and linked orders. **And** no search by partial email or name lists other accounts.
2. **`#7031`**: **Given** the organiser has found an account, **When** they delete it and confirm, **Then** the result is the same as self-service deletion (`#7022`–`#7027`), including the refusal while a competition sign-up is open. **And** the deletion is recorded as made by the organiser.
3. **`#7032`**: **Given** an account holder, a visitor, or anyone without the organiser's sign-in, **When** they try to reach the account search or delete an account other than their own, **Then** they are refused. **And** the organiser's screen offers no way to change an account's details.

---

### Edge Cases

- **Guest checkout with an account holder's email while signed out**: the order is a guest order. It appears in that account (Story 3) because the email matches the verified email. No sign-in is forced.
- **Signed in, ordering for someone else**: the account holder may change the name, not the email. The order is theirs and appears in their account. Delivery to another person's address is allowed as today.
- **Sign-in expires during checkout**: the order is placed as a guest order with the email shown, and appears in the account through Story 3 once the holder signs in again with a verified email.
- **Two accounts, one email**: the sign-in service allows one account per email address (`#5010`, unchanged). An account whose email changes to an address another account already uses is refused by the sign-in service.
- **Email changed to an address with guest orders**: those guest orders appear only once the new address is verified (Story 3).
- **Released orders and a returning shopper**: a person who deleted their account and later asks the organiser about an old order is answered by the organiser from the orders list, by order number and email, as for any guest today.
- **Deleting while a refund is pending**: allowed. The refund continues, and its outcome is mailed to the order's email.
- **Switching off**: with merch off, the orders section and the shop's account features are gone, and the shop's order routes answer as if they did not exist (`#6026`, unchanged). With competitions off, the sign-ups section goes. With both off, the account is unreachable (`#7001`), and no data is deleted by switching off.
- **The sign-in service cannot be reached**: sign-in fails with a message to try again later. Guest checkout and every public page work as before.

## Requirements _(mandatory)_

### Functional Requirements

**One account**

- **FR-001**: The site MUST offer one kind of account for members of the public, used for BJJ Éire competitions and merch. It MUST be reachable while either is switched on, and unreachable while both are off.
- **FR-002**: An account MUST need only basic details to exist: a name and a verified email address. Competitor details MUST be asked for only when the account holder first needs them, at a competition sign-up.
- **FR-003**: The account area MUST show the account holder's details, their competition sign-ups while competitions are on, and their orders while merch is on.
- **FR-004**: _Withdrawn 2026-11-29._ The site is not live, so no existing account needs carrying over.
- **FR-005**: Competition sign-up rules MUST be unchanged: eligibility, the complete-profile check, consent, payment, cancellation and results.
- **FR-006**: An account holder MUST NOT be able to manage the directory, products, stock, orders or competitions. The account grants nothing the organiser's sign-in grants.

**Signing in**

- **FR-007**: A person MUST be able to sign in, and create an account, by entering an email address and a one-time code sent to it. A code MUST be single-use, expire after 10 minutes, and be protected against guessing.
- **FR-008**: An account's email MUST count as verified only when the sign-in service has proved control of it. Only a verified email MAY link guest orders.
- **FR-009**: Sign-in by email code MUST be the only way to sign in to an account. There MUST be no password to create, reset or forget.
- **FR-010**: Public pages and guest checkout MUST never require sign-in, and MUST work when the sign-in service cannot be reached.

**Orders in the account**

- **FR-011**: An order placed while signed in MUST belong to that account from creation. The checkout email MUST be the account's verified email.
- **FR-012**: The orders section MUST list every linked order: orders placed while signed in, plus guest orders whose email equals the account's verified email, ignoring letter case and surrounding spaces only. Released orders MUST never be listed.
- **FR-013**: An account holder MUST be able to see the full details of any linked order without an email link or key, and MUST NOT be able to learn whether any other order exists.
- **FR-014**: Guest checkout MUST keep working as today. No mail MUST carry a link or key that opens an order without sign-in: the secret order link is removed, and an order's details are shown only to a signed-in account it is linked to, or to the organiser.
- **FR-014a**: After payment, the page the shopper returns to MUST show the order number and whether payment is confirmed, and MUST show no items, address, name or email. It MUST offer "View your order", leading to sign-in by email code.
- **FR-015**: Every order mail MUST carry a link that leads to the order in the account after sign-in, except mails about a released order.

**Deleting an account**

- **FR-016**: Before deletion the account holder MUST be told what is erased, what is kept and why, for how long, and that kept orders never return to any account.
- **FR-017**: Deleting an account MUST erase the account, its basic details and its competitor details at once, sign the holder out and refuse earlier sessions.
- **FR-018**: Deleting an account MUST turn every order linked to it, by owner or by verified email, into a released order, kept only for accounting until its existing retention ends and visible only to the organiser.
- **FR-019**: A released order MUST never be linked to any account again, whatever email that account has.
- **FR-020**: A released order that is paid but not dispatched MUST still be dispatchable, cancellable and refundable by the organiser, with mails to its email address.
- **FR-021**: An open merch order MUST NOT block deletion. Existing competition rules that refuse deletion while a sign-up is open MUST stay.
- **FR-022**: Deleting an account MUST keep the existing anonymisation of competition sign-ups and medals (`specs/features/competitions.md`, "Account deletion").
- **FR-031**: An account with no sign-in for 3 years MUST be warned by mail and, 30 days later without a sign-in, deleted with the self-service rules. An account with an open competition sign-up or an undispatched paid order MUST be skipped until that closes.

**Organiser**

- **FR-028**: The organiser MUST be able to find an account by its exact email address and see its basic details, competitor details, competition sign-ups and linked orders.
- **FR-029**: The organiser MUST be able to delete an account on request, with exactly the rules and results of self-service deletion, recorded as made by the organiser.
- **FR-030**: The organiser MUST NOT be able to change an account's details. Only the organiser MAY search accounts.

**Your data**

- **FR-023**: An account holder MUST be able to download, at any time, one file with all the personal data the account area shows, in a common machine-readable format.
- **FR-024**: The export MUST contain nothing about any other person.

**Privacy, security and records**

- **FR-025**: Linking, listing and reading orders MUST rely only on the identity the sign-in service vouches for, never on an email address or identifier the browser sends.
- **FR-026**: Each deletion, release of orders and data export MUST be recorded for the organiser with its time and outcome, without copying the deleted personal data into the record.
- **FR-027**: Order retention MUST be unchanged: six years after payment for a paid order, 30 days after expiry for an unpaid one.

### Key Entities

- **Account**: one sign-in identity with basic details (name, verified email) and optional competitor details. Replaces the competitor profile. Contract to be updated at `specs/database-contracts/competitor.md`.
- **Order**: as in the shop spec, plus who it belongs to (an account, or nobody) and whether it was released by an account deletion. Contract to be updated at `specs/database-contracts/merch-order.md`.
- **Released-order record**: the mark that keeps an order from ever being linked to an account again. Part of the order contract.
- **Data export**: a file produced on request from the account holder's own data. Not stored.

## Success Criteria _(mandatory)_

### Measurable Outcomes

- **SC-001**: A shopper who bought as a guest can see that order in their account within 2 minutes of starting to sign in, with no order number, key or claim step.
- **SC-002**: 100% of an account holder's orders placed while signed in, and of guest orders under their verified email, appear in their orders section. No order belonging to anyone else ever appears.
- **SC-003**: No guest order is ever shown to an account whose email was not verified.
- **SC-004**: After an account is deleted, no released order appears in any account created with the same email, and the organiser can still find and fulfil each one.
- **SC-005**: Every order mail, of every kind, leads the shopper back to that order.
- **SC-006**: Every account holder signs in with their email and a code alone, and no sign-in path asks for a password.
- **SC-007**: Guest checkout takes no more steps than today, and a shopper is never required to create an account.
- **SC-008**: An account holder can download all their data in one step, and the file is complete when checked against the account area.

## Acceptance Coverage _(mandatory)_

Visitor-observable scenarios are proven at T6 by Playwright in `bjjeire-tests`.
Its `playwright-test-planner` reads this section and turns the listed requirement issues into
scenarios. Those issues are GitLab issues in `bjjeire/requirements`. CI stays on GitHub.

- **Acceptance spec**: `bjjeire-tests/specs/features/accounts.md` (new).
- **T6 (bjjeire-tests)**: `#7001`, `#7002`, `#7003`, `#7004`, `#7006`, `#7008`, `#7009`, `#7011`, `#7012`, `#7016`, `#7018`, `#7021`, `#7022`, `#7024`, `#7028`, `#7030`, `#7031`. They use the local sign-in of the test stack (ADR-0014). Scenarios that need a paid order are held, as in the shop spec, until the suite can complete a test payment.
- **Lower tiers only**:
  - `#7007`, `#7010`, `#7013`, `#7014`, `#7015`: ownership and matching rules, owned by API integration tests.
  - `#7017`: code expiry, reuse and guessing, owned by the sign-in service's configuration and checked in its own tests.
  - `#7005`, `#7019`, `#7020`: withdrawn (the site is not live).
  - `#7023`, `#7025`, `#7026`, `#7027`: deletion and retention rules, owned by API integration tests.
  - `#7033`, `#7034`: the inactivity warning and deletion depend on time passing, owned by API integration tests with a fixed clock.
  - `#7029`: export content, owned by an API integration test.
  - `#7032`: organiser-only refusals, owned by API integration tests.

## Assumptions

- **Sign-in service**: accounts stay in the existing Microsoft Entra External ID tenant (ADR-0012). It supports sign-in by a one-time email code and reports whether an email is verified. Turning that on is a change in the terraform repo, which this feature's plan includes.
- **Local stack**: the local sign-in (ADR-0014) counts as a verified email, so every story can be tested without the real tenant.
- **No live accounts**: the site is not live, so there are no existing accounts, orders or mails to carry over. The test dataset is updated to the new shape.
- **Sign in with Google or Apple** is out of scope. The email code covers the same need without a third party.
- **Statuses shown**: the orders section shows orders awaiting payment and every later state, including "Not paid" for an expired checkout until its 30-day retention ends.
- **The organiser's view** of orders is unchanged, except that released orders are marked as such.
- **Saved payment cards** are out of scope. Payment stays on the payment provider's hosted page.
- **Names**: internal names (the `competitor` package, its routes and collections) may stay. The plan decides whether a rename is worth its cost. Every name a visitor sees says "account".
- **Account changes are audited** the way organiser actions already are.
- Deploy remains Flux / AKS / MongoDB unless an ADR says otherwise.
