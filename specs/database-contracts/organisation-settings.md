# Database contract: OrganisationSettings

The one settings document for the organisation this API serves (spec 007 slice 4, [ADR-0021](../../docs/adr/0021-control-plane-second-deployable.md)). The public web address stays in configuration (`bjj-platform.organisation.public-url` and `/config.json`). It is not stored here.

**Collection**: `OrganisationSettings`
**Java**: `com.bjjeire.api.organisation.OrganisationSettings`
**Seeder**: test dataset only, `seeder/data-test/organisation/` (`_template.json` documents the shape). `acceptance-organisation.json` is the one document, id `organisation`, slug `bjjeire`, name `BJJ Éire`, contact `desk@bjjeire.test`, `paymentMode` `CENTRAL`, version 0. There is no production seed: the start-up move creates the document from `bjj-platform.organisation.*` when it is absent.
**API contract**: [../stc/platform/contract.yaml](../stc/platform/contract.yaml)
**Design record**: [../007-tenant-ready-app/data-model.md](../007-tenant-ready-app/data-model.md)

## Document

One document. Its id is the string `organisation`, not a generated ObjectId. It has no `createdAt` or `createdBy`.

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | string | always `organisation` |
| `slug` | `slug` | string | lower-case letters, digits and `-`, 3–40; immutable after creation. Set by the move from `bjj-platform.organisation.slug`. A settings write does not change it |
| `name` | `name` | string | 1–80, stored trimmed. Shown through the admin settings read. The public header still reads `/config.json` |
| `logoUrl` | `logoUrl` | string \| null | https only, or null. A blank is stored as null. Any other scheme is 400 `LogoUrl` |
| `faviconUrl` | `faviconUrl` | string \| null | the same rule, field `FaviconUrl` |
| `contactEmail` | `contactEmail` | string | a valid email, stored trimmed |
| `paymentMode` | `paymentMode` | enum | `CENTRAL` \| `PER_LOCATION`. Default `CENTRAL`. Changed only by `PUT /organisation/admin/payments/mode` with the owner's confirmation (`#9125`); a settings write leaves it as it is |
| `stripeAccountId` | `stripeAccountId` | string \| null | the central payee, a connected Stripe account with charges enabled (`#9120`). Null: central payments are taken on the platform account, as before. Returned only by the payments read |
| `stripeAccountRequestKey` | `stripeAccountRequestKey` | string \| null | the Stripe idempotency key for creating this payee's account: `connect-account-<slug>-<payee>-<uuid>`, stored once before the first create, so a double click opens one account and no other organisation or environment on the same Stripe platform key can replay it. Unset when Stripe refuses the create, because Stripe replays a refusal for its key |
| `pendingStripeAccountId` | `pendingStripeAccountId` | string \| null | the central account created at onboarding and not yet able to take charges. Moved to `stripeAccountId`, with one guarded update, when Stripe reports charges enabled (the payments read or `account.updated`) |
| `financialYearEnd` | `financialYearEnd` | object \| absent | `{month, day}`: the last day of the financial year, which the revenue forecast runs to (spec 010 slice S11). Absent means 31 December. Set only by `PUT /organisation/admin/financial-year-end` (owner); a day the month does not have every year, 29 February included, is refused. A settings write leaves it as it is |
| `version` | `version` | long | 0 when the move creates it, +1 on each settings write. The write filters on the version it was made from; a missing version is 400 and a stale one is 409 |

A logo or favicon that is not https is refused before the version is compared, so a bad address with a stale version is 400.

## Indexes

None. The id is the document.
