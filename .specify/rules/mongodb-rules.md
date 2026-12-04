# MongoDB rules (agents)

Apply when editing domain documents, repositories, seeder JSON, or
`MongoIndexInitializer`. Full narrative: `.claude/rules/mongodb.md`.
Contracts: `specs/database-contracts/`.

## Collections

| Collection | Java type | Seeder dir |
|---|---|---|
| `BjjEireCompetition` | `bjjeirecompetition.BjjEireCompetition` | `seeder/data-test/bjjeire-competitions/` only |
| `Account` | `account.Account` | `seeder/data-test/accounts/` only |
| `DeletedAccount` | `account.DeletedAccount` | (runtime; no seed) |
| `BjjEireCompetitionRegistration` | `registration.BjjEireCompetitionRegistration` | `seeder/data-test/bjjeire-competition-registrations/` only |
| `StripeEvent` | `registration.StripeEvent` | (runtime; 30-day TTL) |
| `Product` | `product.Product` | `seeder/data-test/products/` only |
| `MerchOrder` | `order.MerchOrder` | `seeder/data-test/orders/` only |
| `OrderStripeEvent`, `ShopSettings` | `order.*` | (runtime) |
| `AuditLog` | `audit.AuditLogEntry` | (runtime) |

The Irish directory's `Gym`, `BjjEvent`, `Competition` and `Store` were retired
(spec 006, ADR-0020). The API no longer reads, writes, indexes or seeds them; they
stay in the database until the operator archives and drops them
(`docs/directory-archive.md`). Do not bring them back.

Production has no seed: `seeder/data/` is empty. Test environments seed from `seeder/data-test/`.

## Invariants

- `_id` is a 24-char hex ObjectId string.
- GeoJSON `coordinates` are `[longitude, latitude]`. Dublin is
  `[-6.26, 53.35]`, never `[53.35, -6.26]`.
- `ix_bjjeire_competition_slug_unique` keeps BJJ Éire competition slugs unique.
- Sign-up `academyKey` is `name:<normalised>` and `affiliationKey` the bare
  normalised name (trim, collapse spaces, lower-case, strip accents;
  `bjjeirecompetition.AcademyNames`).

## Indexes (source of truth: `MongoIndexInitializer`)

Read `MongoIndexInitializer` for the current list; it is not copied here.
There is **no** `2dsphere` and no text index. Do not document or depend on
one until it is added with a contract update.

## Writes

- Feature repositories only. Partial `Update().set`. `findAndModify` +
  `returnNew(true)` when the updated doc is returned.
- After any write, `apiCache.removeByTag(...)` for that feature.

## Seeder

- One JSON file per entity. `_template.json` documents the schema.
- Validate with `--spring.profiles.active=seeder --validate` before merging
  data PRs.
- Schema-drift agent compares `_template.json` ↔ Java `@Document` ↔ this
  contract folder.

## Drift

A change to a document field MUST update, in the same PR:

1. Java domain + DTO + command records
2. `seeder/data/<entity>/_template.json` (and data-test if the field is seeded)
3. `specs/database-contracts/<entity>.md`
4. OpenAPI (generated in CI) / SPA types
5. Playwright Zod schemas in `bjjeire-tests` (follow-up PR is acceptable only
   if called out explicitly)
