# Database contract: Account

**Collections**: `Account`, `DeletedAccount` (formerly `Competitor` and `DeletedCompetitor`, dropped at startup: nothing was live; ADR-0019)
**Java**: `com.bjjeire.api.account.Account` (embedded `CompetitorDetails`, `Academy`, `PostalAddress`), `com.bjjeire.api.account.DeletedAccount`
**Seeder**: test dataset only, `seeder/data-test/accounts/` (`_template.json` documents the shape). Real accounts are created only by their holder through `PUT /api/v1/account/me`. The test seed holds two accounts keyed to the local account sign-in (issuer `LocalSignInTokens.ACCOUNT_ISSUER`, subject `local-account:` + SHA-256 of the lower-cased email): `medallist@acceptance.bjjeire.test`, with complete competitor details, which owns two medals of the seeded finished competition; `shopper@acceptance.bjjeire.test`, with basic details only; and `buyer@acceptance.bjjeire.test`, with basic details only, which owns the fulfilled, refunded and waiting orders of `acceptance-order-states.json`, so they never change what the shopper sees. `--prune` never deletes from this collection.
**API contract**: [../stc/accounts/contract.yaml](../stc/accounts/contract.yaml); sign-ups and results in [../stc/competitions/contract.yaml](../stc/competitions/contract.yaml)
**Design record**: [../004-accounts-order-history/data-model.md](../004-accounts-order-history/data-model.md) § Account, research R1 and R11; first built from [../001-tournament-registration/data-model.md](../001-tournament-registration/data-model.md) § Competitor

Personal data under GDPR. No public response is ever built from these
collections (FR-011). Public lists, podiums and rankings read the snapshot on
each sign-up instead (`BjjEireCompetitionRegistration`).

## Account

One per sign-in identity, for BJJ Éire competitions and merch. Private to its
holder and the organiser.

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | ObjectId string | never sent to the SPA; no route takes it |
| `issuer` | `issuer` | string | token issuer: the account tenant, or the local account issuer in local development (ADR-0014). Set on insert only |
| `subject` | `subject` | string | token `sub`. (`issuer`, `subject`) is **unique**. Set on insert only |
| `email` | `email` | string \| null | the token's `email` claim, lower-cased and trimmed: the verified email (research R3). Written on every save, and brought up to the claim on every read of the account or its orders, so guest orders follow it (`#7015`); never taken from the body. Null when the token carries no such claim, and then no guest order links (`#7013`). Served with `emailVerified` (= not null) |
| `firstName` | `firstName` | string | required, ≤ 60, stored trimmed |
| `lastName` | `lastName` | string | required, ≤ 60, stored trimmed |
| `competitorDetails` | `competitorDetails` | `CompetitorDetails` \| null | null until the holder gives them, at their first competition sign-up (`#7003`, `#7004`). A save without them keeps the stored ones |
| `directoryObjectId` | `directoryObjectId` | string \| null | the token's `oid` claim: the person's id in the account tenant. Written on every save and brought up to the claim on every read, like `email`. Kept so the account can be removed from the tenant without the holder's token: by the inactivity sweep (`#7034`) or the organiser (`#7031`) |
| `lastSignInAt` | `lastSignInAt` | Instant | set on every save; on any other account request written only when the stored value is more than a day old (research R9) |
| `inactivityWarnedAt` | `inactivityWarnedAt` | Instant \| null | set when the inactivity warning is mailed (`#7033`); removed by the next save or account request |
| audit | `createdAt` / `createdBy` / `updatedAt` / `updatedBy` | | `createdBy` / `updatedBy` are the holder's `sub` |

The account is **complete** (`profileComplete` in the API) when first name,
last name, and the competitor details' nationality, date of birth, gender and
belt are present. Only a complete account may sign up for a competition
(FR-015). The API accepts an incomplete save; the SPA's competitor-details
step asks for all of them.

### CompetitorDetails (embedded)

| Field | Type | Notes |
|---|---|---|
| `middleName` | string \| null | ≤ 60; blank is stored as null |
| `nationality` | string \| null | ISO 3166-1 alpha-2 (the JDK's `Locale.getISOCountries`) |
| `dateOfBirth` | LocalDate | required when competitor details are sent; in the past |
| `gender` | enum \| null | `MALE`, `FEMALE` |
| `belt` | enum \| null | `WHITE`, `BLUE`, `PURPLE`, `BROWN`, `BLACK` |
| `academy` | `Academy` \| null | null = "no academy" |
| `affiliation` | string \| null | ≤ 80; blank is stored as null |
| `phone` | string \| null | ≤ 30; digits, spaces, brackets, hyphens, optional leading `+` |
| `address` | `PostalAddress` \| null | all-blank is stored as null |

### Academy (embedded)

| Field | Type | Notes |
|---|---|---|
| `gymId` | ObjectId string \| null | a `Gym` id when chosen from the directory; must be an `Active` gym when sent (400 `UNKNOWN_GYM`), except that the gym already in the competitor details is kept even after it leaves the directory |
| `name` | string | ≤ 80. Copied from the gym when `gymId` is set (the typed name is ignored); otherwise the typed name, trimmed |

### PostalAddress (embedded)

| Field | Type | Notes |
|---|---|---|
| `street` | string \| null | ≤ 200 |
| `postcode` | string \| null | ≤ 20 |
| `city` | string \| null | ≤ 100 |
| `region` | string \| null | county or state, ≤ 100 |
| `country` | string \| null | country of residence, ISO 3166-1 alpha-2 |

## DeletedAccount

A sign-in identity whose account was deleted (`#5012`, research R11). The API
refuses with 401 every token of that identity **issued before** `deletedAt`
(by its `iat`; a token without `iat` is refused), even while the external
tenant still holds it (Graph unreachable or not configured). A sign-in after
the deletion is the person signing up again: it starts a new, empty account
(owner's defect report, 2026-11-15). Locally that is always the case, because
the email is the identity.

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | ObjectId string | |
| `issuer` | `issuer` | string | |
| `subject` | `subject` | string | (`issuer`, `subject`) is **unique**. A pseudonymous id: the tenant never reuses it for another person, and a new account for the same email gets a new one |
| `deletedAt` | `deletedAt` | Instant | the latest deletion: set again each time the identity deletes an account |
| `deletedBy` | `deletedBy` | enum | who made the latest deletion: `SELF`, `ORGANISER` or `INACTIVITY` (FR-026) |
| `directoryDeleted` | `directoryDeleted` | boolean | reset to false on each deletion; true once Graph confirmed the user was removed. False means the identity must be removed from the tenant by hand (the API also logs it and counts `account.identity.deletion.failures`) |

No name, email or other personal detail is kept. Records are not expired.

## Indexes

Declared in `config/MongoIndexInitializer`.

| Name | Collection | Keys | Options | Used by |
|---|---|---|---|---|
| `ux_account_identity` | `Account` | `issuer`, `subject` | unique, critical | every `/account/me` route; one account per identity however many saves race (`#5010`) |
| `ix_deletedAccount_issuer_subject_unique` | `DeletedAccount` | `issuer`, `subject` | unique | the revocation check on every account token |
| `ix_account_lastSignInAt` | `Account` | `lastSignInAt` | | the inactivity sweep: accounts not signed in to for 3 years (`#7033`) |
| `ix_account_inactivityWarnedAt` | `Account` | `inactivityWarnedAt` | sparse | the inactivity sweep: warned accounts whose 30 days have passed (`#7034`) |
| `ix_account_email` | `Account` | `email` | sparse, not unique | the organiser's lookup by exact email (`#7030`, research R8) |
| `ix_auditLog_action_entityId_timestampUtc` | `AuditLog` | `action`, `entityId`, `timestampUtc` | | the data export's limit: the account's `AccountDataExported` records in the last hour (`#7028`, research R7) |

## Account deletion

One path, whoever deletes (research R6): the holder (`DELETE /api/v1/account/me`, `SELF`, `#7022`), the
organiser (`ORGANISER`, User Story 7) or the inactivity sweep (`INACTIVITY`, `#7034`). In order:

1. **Blockers.** Each feature may keep the account for now (`AccountDeletionBlocker`):
   - `registration`: a `BjjEireCompetitionRegistration` with `accountId` = the account id (as a string or an ObjectId) and `active: true` in a competition that is not `FINISHED` or `CANCELLED` blocks every deletion. The holder gets 409 `urn:bjjeire:account-deletion-blocked`, telling them to cancel it first (`#7027`). A confirmed sign-up stays active after its competition finishes, and one a result names cannot be cancelled (FR-026), so a finished competition never keeps a medallist from deleting their account (FR-013). A sign-up with no `competitionId`, or whose competition cannot be found, still blocks.
   - `order`: a linked order that is `CONFIRMED` (paid, not dispatched or refunded) blocks the inactivity sweep only. It never blocks the holder or the organiser (FR-021): the order is released and still fulfilled.
2. **`AccountDeleting(accountId, deletedBy)`** is published synchronously, before anything is erased, while the account and its email can still be read. `registration` anonymises the snapshot on the holder's sign-ups (FR-022, [bjjeire-competition-registration.md](bjjeire-competition-registration.md)); `order` releases its linked orders ([merch-order.md](merch-order.md) § Release). A listener that fails stops the deletion, which can be retried; both are idempotent.
3. `DeletedAccount` is upserted with `deletedAt` and `deletedBy`, so the identity's tokens stop working.
4. The `Account` document is removed by (`issuer`, `subject`). Removing by identity after step 3 catches a first save that raced the delete; a save that lands later finds the tombstone, removes its own document and answers 401. `AuditLog` gets `AccountDeleted` with the account id, count 1 and the actor `SELF`, `ORGANISER` or `INACTIVITY`: never the subject, email or name (FR-026).
5. Graph deletes the user by `oid`: the holder's token claim, or `directoryObjectId` when there is no token (not `sub`: Entra issues a different `sub` per application). A failure is logged and counted; the response is still 204.

## Data export

`GET /api/v1/account/me/export` (User Story 6, research R7) reads the account and asks each feature for its part: `registration` adds the account's sign-ups, `order` its linked orders ([merch-order.md](merch-order.md) § Linked orders). The export writes nothing to the account itself; like every account request it counts as a sign-in (§ Inactivity). `AuditLog` gets `AccountDataExported` with the account id, count 1 and the actor `SELF` (FR-026). Five such records in the last hour refuse the next export with 429. The count and the record are separate steps, so requests sent at the same moment can pass a few more; the request-rate limit bounds them. Before the first save there is no `Account` and nothing is recorded.

## Inactivity

`AccountInactivitySweep` runs daily (`bjjeire.account.inactivity-sweep-cron`, default 03:30 UTC; research R9, FR-031):

- **Warning (`#7033`).** An account with no `inactivityWarnedAt` whose `lastSignInAt` (or, with none, `createdAt`) is more than 3 calendar years old, and that no blocker keeps, is claimed by a guarded update that sets `inactivityWarnedAt`, so only one pod mails it. The warning goes to `email`; an account with no email is still marked, and logged. `AuditLog` gets `AccountInactivityWarned`, actor `INACTIVITY`.
- **Deletion (`#7034`).** An account whose `inactivityWarnedAt` is 30 days old or more, and that no blocker keeps, is claimed by a guarded update that removes `inactivityWarnedAt` while it is still due, so only one pod deletes it and a sign-in that cleared it first wins; it is then deleted through the path above as `INACTIVITY`. If that deletion fails, the account is warned again on a later run rather than deleted without notice.
- **Switched off.** While both `BjjEireCompetitions` and `Merch` are off the account cannot be reached (`#7001`), so the sweep does nothing: no holder is warned or deleted while they could not sign in to keep the account.
- **A sign-in** (any save or account request) clears `inactivityWarnedAt` and restarts the 3 years.
