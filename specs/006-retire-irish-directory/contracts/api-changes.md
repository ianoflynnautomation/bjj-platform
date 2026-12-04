# Contract: API changes in 006

An intended breaking change (ADR-0002), committed as `feat!:`. The published OpenAPI and the Pact file change in the same PR.

## Retired routes (this release only)

| Route | Methods | Answer |
|---|---|---|
| `/api/v1/gym`, `/api/v1/gym/**` | all | `410 Gone`, `application/problem+json`: `{ "type": "urn:bjjeire:directory-closed", "title": "The BJJ Éire directory has closed", "status": 410, "detail": "Gyms, events and stores are no longer listed. See /competitions and /shop.", "instance": "<path>" }` |
| `/api/v1/bjjevent`, `/**` | all | as above |
| `/api/v1/store`, `/**` | all | as above |
| `/api/v1/competition`, `/**` | all | as above |

- No token is needed, and a valid token changes nothing. A token that fails validation is still answered 401 by the resource server before the route is reached. Read-only mode doesn't apply. The rate limit applies.
- The routes aren't in the OpenAPI document.
- **Next release**: removed entirely (404 by the SPA fallback). They must be removed before sub-record 007 uses `/api/v1/competition`.

`#9004`

## Feature flags

`GET /api/v1/featureflag`: the response no longer contains `BjjEvents`, `Gyms`, `Competitions`, `Stores`, `GymsMap` or `EventsMap`. `BjjEireCompetitions` and `Merch` are unchanged. `#9011`

## New: academy suggestions

```
GET /api/v1/bjjeire-competition/academies?q={text}
```

| | |
|---|---|
| Auth | Public. Governed by `BjjEireCompetitions` (the existing feature-gate answer when off) |
| `q` | Required, 2–40 characters after trimming. Otherwise 400 problem `urn:bjjeire:validation-error` |
| 200 | `[{ "name": "Gym X" }, …]`, at most 10, ordered by number of confirmed sign-ups (descending), then name |
| Source | Confirmed sign-ups only (research R3). Never private profile data |
| Cache | Public API cache, 5 minutes |

`#9013`

## Changed: academy input

| Route | Change |
|---|---|
| `PUT /api/v1/account/me` (competitor details) | `academy` is `{ "name": string }` or `null`. Sending `gymId` (with or without a name) gives 400 `urn:bjjeire:validation-error`, code `ACADEMY_GYM_RETIRED` |
| Organiser academy correction and team merge (`POST /api/v1/bjjeire-competition/{id}/team-merge`, `MergeTeamsCommand`) | `targetGymId` removed. Sending it gives 400, code `ACADEMY_GYM_RETIRED`. A typed target name only. `#9014` |
| Responses with `academy` (account, sign-ups, competitor lists, admin) | `academy.gymId` no longer returned. `academy.name` unchanged |

Retired problem codes: `UNKNOWN_GYM`, `GYM_NOT_ALLOWED`.
