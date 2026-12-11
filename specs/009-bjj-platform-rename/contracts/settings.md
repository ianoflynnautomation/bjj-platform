# Contract: the app's settings under the platform name

**Requirement**: FR-011, `#9188` · **Research**: R7

The tenant API reads these settings from its environment. The deploy repo's values, the gitops values, `.env.example` and the docker compose files pass them in. This file lists every name that changes. Each new name is Spring's relaxed-binding form of its property: the property prefix `bjjeire` becomes `bjj-platform`, and its environment form is `BJJPLATFORM_`.

## Renamed

| Property | Old environment name | New environment name |
| -------- | -------------------- | -------------------- |
| `bjj-platform.tenant` | `BJJEIRE_TENANT` | `BJJPLATFORM_TENANT` |
| `bjj-platform.auth.writer-scope` | `BJJ_EIRE_WRITER_SCOPE` | `BJJPLATFORM_AUTH_WRITERSCOPE` |
| `bjj-platform.organisation.slug` | `BJJEIRE_ORGANISATION_SLUG` | `BJJPLATFORM_ORGANISATION_SLUG` |
| `bjj-platform.organisation.name` | `BJJEIRE_ORGANISATION_NAME` | `BJJPLATFORM_ORGANISATION_NAME` |
| `bjj-platform.organisation.public-url` | `BJJEIRE_ORGANISATION_PUBLIC_URL` | `BJJPLATFORM_ORGANISATION_PUBLICURL` |
| `bjj-platform.organisation.mail-sender-name` | `BJJEIRE_ORGANISATION_MAIL_SENDER_NAME` | `BJJPLATFORM_ORGANISATION_MAILSENDERNAME` |
| `bjj-platform.organisation.contact-email` | `BJJEIRE_ORGANISATION_CONTACT_EMAIL` | `BJJPLATFORM_ORGANISATION_CONTACTEMAIL` |
| `bjj-platform.bootstrap.location.{name,street,postcode,city,region,country,time-zone,currency}` | `BJJEIRE_BOOTSTRAP_LOCATION_*` | `BJJPLATFORM_BOOTSTRAP_LOCATION_{NAME,STREET,POSTCODE,CITY,REGION,COUNTRY,TIMEZONE,CURRENCY}` |
| `bjj-platform.seeder.data-root` | `BJJEIRE_SEEDER_DATAROOT` | `BJJPLATFORM_SEEDER_DATAROOT` |
| `bjj-platform.cors.allowed-origins[n]` | `BJJEIRE_CORS_ALLOWEDORIGINS_<n>` | `BJJPLATFORM_CORS_ALLOWEDORIGINS_<n>` |
| any other `bjj-platform.*` key set from the environment, such as feature flags or read-only mode | `BJJEIRE_…` | `BJJPLATFORM_…` |

Spring's relaxed binding removes hyphens. `public-url` therefore binds from `PUBLICURL`, not `PUBLIC_URL`, and the hand-written placeholders in `application.yml` use that same form. A key in the wrong form is ignored. That is why the organisation keys are covered by the startup refusal below.

Checked on 2026-12-07 (tasks.md T005) across the API's resources, `.env.example`, the compose files, the gitops and deploy repos, and also the tests and terraform repos: every `BJJEIRE_*` and `BJJ_EIRE_*` name the API reads is listed above. `BJJEIRE_BOOTSTRAP_LOCATION_TIME_ZONE` is one of the bootstrap rows (`…_TIMEZONE`).

## Not settings

These match the search but the API does not read them:

- `BJJ_EIRE_{TESTS,GITOPS,DEPLOY,TERRAFORM}_ROOT` are dev container mount variables, kept (FR-006).
- `BJJEIRE_COMPETITIONS_FLAG` is a tests-repo setting, renamed `COMPETITIONS_FLAG` (FR-013, T055).
- `BJJEIRE_COMPETITION_COPY`, `BJJEIRE_COMPETITION_ADMIN_COPY`, `BJJEIRE_COMPETITION_TEST_IDS`, `BJJEIRE_COMPETITION_ADMIN_TEST_IDS`, `BJJEIRE_COMPETITIONS_ROUTE`, `BJJEIRE_COMPETITIONS_API_ROUTE` and `BJJEIRE_COMPETITIONS_ON_TAG` are tests-repo code constants, renamed to `COMPETITION*` (FR-013, T054).

## Unchanged

- Settings outside the prefix: `FEATURE_*`, `STRIPE_*`, `MAIL_FROM`, `ACCOUNT_*`, `REGISTRATION_*`, `METRICS_PORT`, `SEED_DATASET`, `CORS_ALLOWED_ORIGIN`, `SPRING_*`.
- The log field `tenant` and the metric tag `tenant`.
- The SPA's `/config.json` keys (ADR-0026).

## Behaviour

- The old names are not read. No alias or fallback maps `BJJEIRE_*` to the new properties.
- Outside the `local` profile, the API refuses to start if `name`, `slug`, `public-url` or `contact-email` under `bjj-platform.organisation` is missing or invalid (`OrganisationSettingsGuard`, #9142). The error names each missing property. With only the old names set, all four are missing.
- The trace resource attribute becomes `bjj_platform.tenant`, which was `bjjeire.tenant`. Its value is still the tenant slug.

## Proven by

`#9188` is a T2 test in `OrganisationSettingsIT` with two cases:

- only the old names set: the context fails and the error names the missing settings;
- only the new names set: the context starts and binds the organisation. (`/config.json` comes from the SPA container's `APP_*` settings, not from the API.)
