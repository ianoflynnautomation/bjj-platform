# Data Model: BJJ Éire Accounts and Order History

The shapes here become `specs/database-contracts/account.md`, which replaces `competitor.md`, and edits to `merch-order.md` when each slice ships. Personal data under GDPR is marked. No public response is built from these collections.

## Account (collection `Account`, replaces `Competitor`)

One per sign-in identity. Private to its holder and the organiser.

| Field | Mongo | Type | Rules |
|---|---|---|---|
| `id` | `_id` | ObjectId string | never sent to the SPA; no account route takes it, only organiser routes |
| `issuer` | `issuer` | string | token issuer, set on insert only |
| `subject` | `subject` | string | token `sub`, set on insert only. (`issuer`, `subject`) is **unique** (`ux_account_identity`) |
| `email` | `email` | string \| null | personal. From the validated token's `email` claim only, lower-cased and trimmed, refreshed on each sign-in touch. Null when the claim is absent, and then no guest order links (R3). Indexed for organiser lookup and guest-order linking (`ix_account_email`) |
| `firstName` | `firstName` | string | personal. Required on first save, ≤ 60, trimmed |
| `lastName` | `lastName` | string | personal. Required on first save, ≤ 60, trimmed |
| `competitorDetails` | `competitorDetails` | `CompetitorDetails` \| null | null until the first competition sign-up asks for it |
| `lastSignInAt` | `lastSignInAt` | instant | written when more than a day old (R9) |
| `inactivityWarnedAt` | `inactivityWarnedAt` | instant \| null | set by the warning mail, cleared on sign-in |
| `directoryObjectId` | `directoryObjectId` | string \| null | as built (slice 5): the token's `oid`, refreshed like `email`, so the sweep and the organiser can remove the tenant identity without the holder's token |
| audit | `createdAt` / `createdBy` / `updatedAt` / `updatedBy` | | `createdBy` / `updatedBy` are the holder's `sub` |

### CompetitorDetails (embedded)

These are the existing competitor fields, unchanged in rules: `middleName`, `nationality` (ISO 3166-1 alpha-2), `dateOfBirth` (past), `gender`, `belt`, `academy` (`Academy`), `affiliation` (≤ 80), `phone` (≤ 30), `address` (`PostalAddress`).

**Complete** (`profileComplete`) means first name, last name, nationality, date of birth, gender and belt are present. Only a complete account may sign up for a competition.

### State

`created` (basic details saved) → `has competitor details` (optional) → `warned` (inactive 3 years) → `deleted`.

A sign-in from `warned` returns the account to its previous state.

## DeletedAccount (collection `DeletedAccount`, replaces `DeletedCompetitor`)

This is the revocation record, as today: it holds issuer, subject hash and deletion time, and refuses sessions issued before the deletion. It holds no email.

It gains `deletedBy`, one of `SELF`, `ORGANISER` or `INACTIVITY` (FR-026).

## MerchOrder (collection `MerchOrder`, changed)

| Change | Field | Type | Rules |
|---|---|---|---|
| **added** | `accountId` | ObjectId string \| null | set at creation from a valid account token (`#7007`); removed on release |
| **added** | `releasedAt` | instant \| null | set when the account it belonged to, by id or by email, is deleted. A released order never links again (`#7024`) |
| **removed** | `accessKey` | | ADR-0018 is superseded (R5) |
| unchanged | `email` | string | personal. Lower-cased; equals the account's email when `accountId` is set |
| unchanged | `retainUntil` | instant | retention is unchanged (`#7026`) |

**Indexes:**
- added: `ix_order_account_created` (`accountId`, `createdAt` desc; partial on `accountId` existing);
- added: `ix_order_guest_email_created` (`email`, `createdAt` desc). As built, not partial: a partial filter cannot express "field absent", so the query checks `accountId` and `releasedAt` on the email's few orders;
- unchanged: the rest. All are declared in `config/MongoIndexInitializer`.

### Linked orders (read-time rule)

`accountId == account.id` OR (`accountId` absent AND `releasedAt` absent AND `email == account.email`, when `account.email` is not null).

### Release (on account deletion)

For every linked order: set `releasedAt = now` and remove `accountId`. An order that is already released is unchanged (idempotent). Status, payment, refund, lines, delivery and `retainUntil` are untouched.

## BjjEireCompetitionRegistration (unchanged shape)

`competitorId` is renamed `accountId` in the same rename (R1). The test seed moves with it. Anonymisation on deletion is unchanged.

## AuditLog (existing collection)

New actions (as built, in the enum's PascalCase: `AccountDeleted`, `AccountOrdersReleased`, `AccountInactivityWarned`; the export's follows with slice 6):
- `ACCOUNT_DELETED` (actor `SELF`, `ORGANISER` or `INACTIVITY`);
- `ACCOUNT_ORDERS_RELEASED` (the account id, the released order ids and the count);
- `ACCOUNT_DATA_EXPORTED`;
- `ACCOUNT_INACTIVITY_WARNED`.

Entries hold ids and counts only, never the deleted email or name (FR-026).

## Test seed

- `seeder/data-test/competitors/` becomes `seeder/data-test/accounts/`. The medallist profile `medallist@acceptance.bjjeire.test` gets its fields moved under `competitorDetails`.
- The test dataset adds:
  - one account with **no** competitor details (`shopper@acceptance.bjjeire.test`);
  - two orders: one owned by that account, and one guest order under its email.

  Order states are seeded directly, so the T6 order scenarios need no Stripe payment.
