# Java / Spring Boot rules (agents)

Apply when editing `src/bjjeire-api/`. Full narrative: `.claude/rules/api.md`,
ADR-0001, ADR-0002.

## Placement

- New types go in the feature package: for BJJ Éire competitions `com.bjjeire.api.{bjjeirecompetition,registration}`, for merch `{product,order}`, and `account` for both. The Irish directory's `gym`, `event`, `competition`, `store` and `deactivation` packages were retired (spec 006, ADR-0020); do not bring them back.
- `common/` only when two or more features need the type.
- Controllers inject the feature service only — no repositories in controllers.

## HTTP

- Routes are the singular lowercase `ApiRoutes` constants
  (`/api/v1/bjjeire-competition`, `/api/v1/registration`, `/api/v1/account`,
  `/api/v1/product`, `/api/v1/order`). Do not add a PascalCase alias. The
  retired directory routes answer 410 for one release (`web.RetiredDirectoryController`).
- List endpoints take `page` (1-based) and `pageSize` (max 100, otherwise the
  default 20) and return `PagedResponse<T>` via `PagedResponses`.
- A write answered with 405 is `ReadOnlyModeFilter` (on by default), not a
  missing mapping.
- Reads return DTOs, never domain entities. Writes accept `*Command` records.
- BJJ Éire competition routes (`/api/v1/bjjeire-competition`, `/api/v1/registration`) are gated by the `BjjEireCompetitions` flag, merch routes by `Merch`, and account routes by either; all skip `ReadOnlyModeFilter`. Account routes need `ROLE_ACCOUNT`; never map an account-tenant scope to an authority (ADR-0012, ADR-0019).
- Public GET; writes require Entra Bearer. Do not add per-controller
  exception handling — `web.ApiExceptionHandler` returns `ProblemDetail`.

## Domain / persistence

- `@Document(Entity.ENTITY_NAME)` — collections are listed in
  `.specify/rules/mongodb-rules.md`.
- IDs are 24-char hex ObjectIds (`@ValidObjectId` on path variables).
- GeoJSON: `[longitude, latitude]`.
- Partial updates: typed `Update().set(...)`. Invalidate `ApiCache` tags after
  writes (`BJJEIRE_COMPETITIONS_TAG`, `MERCH_TAG`).
- Indexes are declared in `MongoIndexInitializer`, not ad-hoc in repositories.

## Tests

- `*Test`: Mockito / standalone MockMvc. Method names `should{Behaviour}`.
- `*IT`: extend `testsupport.MongoIntegrationTest` (Testcontainers Mongo).
  Never mock Mongo in ITs.
- OpenAPI class names are the published schema names — renaming is breaking.

## Do not

- Introduce a layered `controller/service/repository` top-level package.
- Call Mongo from a controller.
- Add a CI job without also listing it in the aggregator (`pr_complete` /
  `main_complete`), except `atest_analyze`.
