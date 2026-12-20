---
description: MongoDB, seeder, and data conventions, including query safety
paths:
  - src/bjjeire-api/
  - seeder/
---

# MongoDB Conventions

## Connection
- `MONGODB_URI` and `MONGODB_DATABASE` feed `spring.mongodb.uri` and `spring.mongodb.database`. Spring Boot 4 ignores the old `spring.data.mongodb.*` connection keys without an error
- URI format: `mongodb://{user}:{password}@{host}:{port}/{db}?authSource=admin&authMechanism=SCRAM-SHA-256`
- The URI holds credentials. Do not hardcode it, commit it in a fixture, or log it

## Documents
- Collections are `BjjEireCompetition`, `Account`, `DeletedAccount`, `BjjEireCompetitionRegistration`, `StripeEvent`, `Product`, `MerchOrder`, `OrderStripeEvent`, `ShopSettings`, `OrganisationSettings`, `Location`, `featureSettings`, `members`, `payers`, `membershipPlans`, `memberships`, `classes`, `classSessions`, `payments`, `invoices`, `refunds`, `discounts`, `billingSettings`, `attendance`, `checkInPoints`, `accessEvents`, `memberCodes`, `accessSettings`, `beltSystems`, `rankRequirements`, `curriculumItems`, `memberRanks`, `promotions`, `curriculumSignOffs`, `metricRollups`, `reportSchedules`, `forecasts`, `memberHealth`, `bookings`, `bookingRules`, `privateSlots`, `sales`, `tillDays`, `posItems`, `posReaders`, `pushSubscriptions`, `notificationPreferences`, `memberAppDeliveries`, and `AuditLog`. The retired directory's `Gym`, `BjjEvent`, `Competition` and `Store` stay in the database, unread, until the operator archives and drops them (`docs/directory-archive.md`, ADR-0020). Each domain class declares the name as `ENTITY_NAME` and uses `@Document(ENTITY_NAME)`
- Product photos live in the GridFS bucket `productPhotos`, one file per content, named by its SHA-256 (`product.ProductPhotoStore`). Only that class reads or writes the bucket
- An embedded property named `id` is stored as `_id` (`ProductSize.id` is `sizes._id`). Typed `Criteria` on the entity class map it; a raw array filter must say `_id`
- `event_publication` belongs to Spring Modulith's event publication registry (ADR-0017). Its shape is the library's; feature code never queries it
- MongoDB runs as a single-node replica set (`rs0`) in every environment, because the registry writes in transactions. Compose starts it through `tools/mongodb/`; integration tests use `MongoDBContainer.withReplicaSet()`. UUIDs are encoded `STANDARD` (`MongoConfig`)
- IDs are 24-char hex ObjectId strings
- GeoJSON coordinates are `[longitude, latitude]`: `{ "type": "Point", "coordinates": [lng, lat] }`. Dublin is `[-6.26, 53.35]`

## Indexes
- `config/MongoIndexInitializer` is the only place indexes are declared. Read it before writing a query; do not copy an index list into a rule or spec
- There is no geospatial (`2dsphere`) index and no text index. Do not write a `$near`, `$geoWithin`, or `$text` query without adding the index there and updating `specs/database-contracts/`
- `ix_bjjeire_competition_slug_unique` enforces the unique BJJ Éire competition slug

## Queries and writes
- Use Spring Data repositories per feature (`CompetitionRepository`, …) with derived queries or typed `Query` / `Criteria`
- Never build a query from concatenated user input, never pass user input as a field name, and never use `$where`
- Partial updates use typed `Update().set(field, value)`. Use `findAndModify` with `returnNew(true)` when the updated document is returned
- After every write, call `apiCache.removeByTag(...)` with the feature's tag (`ApiCache.COMPETITIONS_TAG`, `MERCH_TAG`)

## Seeder (`seeder/` data + `com.bjjeire.api.seeder`)
- `seeder/data/` is empty since the Irish directory was retired (spec 006): production has no seed. BJJ Éire competitions have a test seed only (`seeder/data-test/bjjeire-competitions/`): the `BjjEireCompetition` collection is skipped, never pruned, outside `SEED_DATASET=test`. The test dataset also seeds one finished competition's sign-ups (`seeder/data-test/bjjeire-competition-registrations/`) and the accounts behind it (`seeder/data-test/accounts/`: the medallist who owns two of its medals, and a shopper with basic details only); `--prune` never touches those two collections (`SeederCollection.prunable`), because acceptance runs write them through the API. BJJ Éire merch has a test seed only too (`seeder/data-test/products/`), and the seeder loads the photos those products name from `seeder/data-test/product-photos/` into GridFS. `_template.json` in each directory documents the schema
- `seeder/data-test/` is the test dataset. `SEED_DATASET=test` selects it, and the local compose override defaults to it
- Run it with the compose `seed` profile (command in `README.md`), or `java -jar target/bjjeire-api-*.jar --spring.profiles.active=seeder`. Add `--validate` for a dry run
- The API caches list responses, so restart it after reseeding

## Changing a document field
Update all of these in the same pull request:

1. The Java domain class, DTO, and command records
2. `seeder/data/<entity>/_template.json`, and `seeder/data-test/` if the field is seeded
3. `specs/database-contracts/<entity>.md`
4. The SPA handwritten types in `src/bjjeire-app/src/types/` (the generated OpenAPI types are rebuilt in CI)
5. The Zod schemas in `bjjeire-tests`, or say in the pull request that they follow separately
