# Quickstart: validating 006

Run everything in the dev container. Test names marked **(planned)** are created by the build.

## 1. API

```bash
mvn -pl src/bjjeire-api test -Dtest='RetiredDirectoryIT,FeatureFlagIT,AcademySuggestionsIT,AcademyKeyMigrationIT'   # (planned)
mvn -pl src/bjjeire-api test -Dtest='*Registration*IT,*Account*IT,*Product*IT,*Order*IT'                           # existing: still green (SC-005)
```

Then locally (`docker compose up -d`):

```bash
for p in gym bjjevent store competition; do curl -s -o /dev/null -w "$p %{http_code}\n" localhost:8080/api/v1/$p; done   # all 410
curl -s -X POST localhost:8080/api/v1/gym -H 'content-type: application/json' -d '{}' | jq .type                           # "urn:bjjeire:directory-closed"
curl -s localhost:8080/api/v1/featureflag | jq 'keys'                                                                         # no Gyms/BjjEvents/Stores/Competitions/maps
curl -s 'localhost:8080/api/v1/bjjeire-competition/academies?q=gy' | jq                                                       # names from confirmed sign-ups only
```

**Academy keys**: in the seeded test data, the team-points table for a finished BJJ Éire competition is the same before and after starting the new API (SC-003). Compare `GET /api/v1/bjjeire-competition/{slug}/results` captured before the upgrade with the output after it.

## 2. SPA

```bash
cd src/bjjeire-app && npm run lint && npm run typecheck && npm test
npm run gen:api-types   # then reorder and Prettier, per the regenerating-types note, before committing
```

In the browser, with `BjjEireCompetitions` and `Merch` on:
- The navigation shows Competitions, Shop and About only.
- `/gyms/abc`, `/events` and `/stores?search=x` land on the closure page.
- `/shop?search=x` shows Shop with no stale search.
- `/` opens Competitions.
- On a profile, the academy field suggests names as you type, and accepts free text.

With both switches off, `/` opens About. Check the closure page in the light, dark and competition themes and at phone width.

```bash
curl -sI localhost:3000/directory-closed | grep -i x-robots-tag   # noindex
```

## 3. Contracts

`check_openapi_breaking` and `check_frontend_api_compat` report the break. The PR description records it as intended (ADR-0002). The Pact file has no gym, event, store or directory competition interactions, and has one academy suggestions interaction.

## 4. Archive (operator, per `docs/directory-archive.md`)

On dev:
1. Take the archive and record the counts.
2. Run `mongorestore --dryRun` against a scratch database.
3. Check the counts match (SC-004).

## 5. Acceptance

The `bjjeire-tests` coordinated PR is green for `#9001`–`#9003`, `#9005`–`#9010`, `#9012` and `#9013`, and no withdrawn spec remains in its run.

## Done when

All of the above pass. The README, the architecture docs and AGENTS.md mention the directory only in the single retirement line (SC-007). Constitution 1.4.1 is merged.
