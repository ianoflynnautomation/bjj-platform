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
| `directoryDeleted` | `directoryDeleted` | boolean | reset to false on each deletion; true once Graph confirmed the user was removed. False means the identity must be removed from the tenant by hand (the API also logs it and counts `account.identity.deletion.failures`) |

No name, email or other personal detail is kept. Records are not expired.

## Indexes

Declared in `config/MongoIndexInitializer`.

| Name | Collection | Keys | Options | Used by |
|---|---|---|---|---|
| `ux_account_identity` | `Account` | `issuer`, `subject` | unique, critical | every `/account/me` route; one account per identity however many saves race (`#5010`) |
| `ix_deletedAccount_issuer_subject_unique` | `DeletedAccount` | `issuer`, `subject` | unique | the revocation check on every account token |

## Account deletion

`DELETE /api/v1/account/me`, in order:

1. Refused with 409 `urn:bjjeire:has-active-registration` while the caller has a `BjjEireCompetitionRegistration` with `accountId` = their account id (as a string or an ObjectId) and `active: true` in a competition that is not `FINISHED` or `CANCELLED`. A confirmed sign-up stays active after its competition finishes, and one a result names cannot be cancelled (FR-026), so a finished competition never keeps a medallist from deleting their account (FR-013). A sign-up with no `competitionId`, or whose competition cannot be found, still blocks.
2. `DeletedAccount` is upserted, so the identity's tokens stop working.
3. The `Account` document is removed by (`issuer`, `subject`) and the delete audited. Removing by identity after step 2 catches a first save that raced the delete; a save that lands later finds the tombstone, removes its own document and answers 401.
4. Graph deletes the user by the token's `oid` claim (not `sub`: Entra issues a different `sub` per application). A failure is logged and counted; the response is still 204.

Between steps 1 and 2, `AccountDeleting(accountId)` is published
synchronously, so `registration` anonymises the snapshot on the holder's
earlier sign-ups before anything else changes (FR-013,
[bjjeire-competition-registration.md](bjjeire-competition-registration.md)). A
listener that fails stops the deletion, which can be retried.
