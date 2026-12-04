# Data Model: Retire the Irish Directory

**Spec**: [spec.md](spec.md) · **Research**: [research.md](research.md)

No new collections. Four collections are retired, and one embedded shape changes.

## Retired collections

| Collection | Contract | This release | Follow-up release |
|---|---|---|---|
| `Gym` | `specs/database-contracts/gym.md` → Withdrawn | Archived (R6). The API no longer reads or writes it. Its indexes are no longer created | Dropped by the operator script after a week with no reads |
| `BjjEvent` | `bjj-event.md` → Withdrawn | Same. Its TTL index is no longer maintained, but the existing index keeps expiring documents until the drop | Dropped |
| `Competition` (directory) | `competition.md` → Withdrawn | Same | Dropped. The name is free for 007 |
| `Store` | `store.md` → Withdrawn | Same | Dropped |

**Archive record** (in the run-book, not the database): environment, date, collection, document count, archive path and the restore dry-run result.

## Academy (embedded in Account competitor details and in BjjEireCompetitionRegistration)

| Field | Before | After |
|---|---|---|
| `academy.name` | string ≤ 80. Copied from the gym when `gymId` is set | string ≤ 80, typed (trimmed), or `null` for "no academy". **Unchanged for stored data** (`#9012`) |
| `academy.gymId` | ObjectId \| null. Must be an active gym when sent | **Write: not accepted** (400 if sent). Stored values kept as history. Not returned |
| `academyKey` (registration) | `gym:<gymId>` or `name:<normalised>` | Always `name:<normalised>`. Start-up rewrites every key that differs, including the `gym:` ones, from the stored name (research R3) |
| `affiliationKey` (registration) | `<trimmed, lower-cased, spaces collapsed>` | The same normalisation with accents stripped, still with no prefix, so the organiser's team merge keeps its key format. Rewritten at start-up the same way |

As built (2026-12-03): accounts store no grouping keys, so the migration touches sign-ups only.

**Normalisation** (shared by the keys and suggestions): trim; collapse whitespace; lower-case; strip accents (Unicode NFD without combining marks). "Gym X", "gym  x" and "Gým X" all give `gym x`.

## Academy suggestion (read model, no storage)

`{ name: string }`. Distinct display names from `BjjEireCompetitionRegistration.academy.name` where the sign-up is confirmed, grouped by normalised key. The most frequent display spelling per key is returned. Up to 10 results.

## Feature flags (config)

Removed: `BjjEvents`, `Gyms`, `Competitions`, `Stores`, `GymsMap`, `EventsMap`. Kept: `BjjEireCompetitions`, `Merch`.
