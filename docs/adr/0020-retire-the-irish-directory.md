# ADR-0020: Retire the Irish directory; competitions and Shop are BJJ Éire's own

- **Status:** Accepted
- **Date:** 2026-12-03
- **Applies to:** `common.ApiRoutes`, `config.SecurityConfig`, `config.ReadOnlyModeFilter`, `config.MongoIndexInitializer` (academy keys), `bjjeirecompetition.AcademyNames`, `web.FeatureFlag`; the SPA's `config/paths.ts` (`legacyRedirects`), `config/features.ts`, `pages/DirectoryClosedPage.tsx`, `Caddyfile`; [specs/006-retire-irish-directory/](../../specs/006-retire-irish-directory/). Amends [ADR-0015](0015-bjjeire-competitions-inside-competitions.md) and [ADR-0016](0016-bjjeire-merch-guest-checkout.md). Constitution 1.4.1.

## Context

BJJ Éire began as a read-only directory of other people's gyms, events,
competitions and stores. ADR-0015 put BJJ Éire's own competitions in a featured
section above the competition directory, and ADR-0016 put merch above the store
directory on Shop.

The owner asked to "remove irish gyms, events and shops. keep bjjeire
tournaments and merch" (spec 005, sub-record 006). Nothing is live in
production yet, but the earlier public site left bookmarks and search entries
for the directory pages. Competitors chose their academy from the gym directory,
and team points grouped those academies by gym id.

## Decision

**The directory is gone.** The `gym`, `event`, `store`, `competition` and
`deactivation` packages, their SPA features and pages, their seed data, their
feature flags (`BjjEvents`, `Gyms`, `Competitions`, `Stores`, `GymsMap`,
`EventsMap`) and the issue-to-pull-request intake are deleted. Competitions
shows BJJ Éire competitions on `BjjEireCompetitions`; Shop shows merch on
`Merch`. The home address lands on the first of Competitions, Shop, About that
is on.

**Old links land on a closure page.** `/gyms/*`, `/events/*` and `/stores/*`
redirect to `/directory-closed`, which says the directory closed and links to
what is on. It is out of the site map and `noindex`, as a meta tag and as
Caddy's `X-Robots-Tag` header.

**Old API routes answered 410 for one release, then went.** (Done: release 2.0.0 answered 410; tasks.md T055 removed the controller, the four route constants and their rules, so the routes now answer as any unknown address.) `RetiredDirectoryController`
answers every method on the four directory prefixes with
`urn:bjjeire:directory-closed`, to everyone, ahead of read-only mode. It is
hidden from OpenAPI, and the removed paths are recorded in
`contracts/openapi-accepted-breaks.txt`. The next release deletes it and the
four route constants, before sub-record 007 reuses `/api/v1/competition`.

**Academies are typed names.** `academy.gymId` and `targetGymId` are refused
with 400 `ACADEMY_GYM_RETIRED`. Suggestions come from
`GET /api/v1/bjjeire-competition/academies`, names on confirmed sign-ups only.
Team keys are always `name:<normalised>` (trim, collapse spaces, lower-case,
strip accents, `AcademyNames`); a start-up migration rewrites stored keys from
stored names, so a gym once picked and the same name typed later are one team.

**The data is archived, not dropped here.** The four collections stay until an
operator archives and drops them (`docs/directory-archive.md`).

## Consequences

- Competitions and Shop no longer have a directory to fall back on: with
  `BjjEireCompetitions` off, `/competitions` redirects to the default page, and
  with `Merch` off there is no Shop. ADR-0015's "featured section above the
  directory" and ADR-0016's "merch above the store directory" no longer apply.
- Reintroducing any of the retired flags or routes brings back a page with no
  code behind it. Reusing `/api/v1/competition` before the 410 controller is
  deleted shadows nothing, because the controller maps it first: delete the
  controller first.
- Two directory gyms that shared a name now count as one academy. The
  organiser can split them with the team tools.

## Alternatives considered

- **A 404 for old links.** Loses the explanation; rejected.
- **Redirect old links to Competitions.** Confusing for someone who asked for a
  gym; rejected.
- **Keep a hidden copy of the gym list for the academy picker.** The owner
  rejected it (spec 006, Q1).
- **Drop the collections at start-up.** Irreversible and untestable; the
  archive run-book does it by hand after a week with no reads.
