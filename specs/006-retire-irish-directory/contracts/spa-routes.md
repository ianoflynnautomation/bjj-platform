# Contract: SPA routes and indexing in 006

| Path | Before | After | Spec |
|---|---|---|---|
| `/gyms`, `/gyms/*` | Gyms directory | Redirect (replace) → `/directory-closed` | `#9002` |
| `/events`, `/events/*` | Events directory | Redirect → `/directory-closed` | `#9002` |
| `/stores`, `/stores/*` | Redirect → `/shop` | Redirect → `/directory-closed` | `#9002` |
| `/directory-closed` | — | The closure page: heading, a short explanation, links to Competitions and Shop (each shown only if its switch is on) and to About. `noindex` | `#9002`, `#9010` |
| `/competitions` | Directory + featured BJJ Éire section | BJJ Éire competitions only. Existing empty state. Shown when `BjjEireCompetitions` is on | `#9006` |
| `/shop` | Merch + store directory | Merch only. Existing empty state. Shown when `Merch` is on. Query parameters other than the merch ones are dropped (replace) | `#9007`, `#9009` |
| `/` and unknown paths | First enabled of events, gyms, competitions, stores, else `/about` | First enabled of `/competitions`, `/shop`, else `/about` | `#9008` |
| Navigation | Events, Gyms, Competitions, Shop, About | Competitions, Shop (each when on), About | `#9001` |

## Indexing

- `public/sitemap.xml`: `/`, `/competitions`, `/shop`, `/about`. No retired path, and not `/directory-closed`. `#9005`
- `Caddyfile`: `X-Robots-Tag: noindex` on `/directory-closed`, `/gyms*`, `/events*`, `/stores*`.
- `/directory-closed` also renders `<meta name="robots" content="noindex">`.
- `robots.txt`: unchanged (it allows everything, and the sitemap is linked).

## Copy and test ids

- Copy: a new `directoryClosed` block in `config/content/` (exported through `ui-content.ts`). Gym, event and store copy is removed.
- Test ids: a new `constants/directoryClosedDataTestIds.ts` (`page`, `heading`, `competitionsLink`, `shopLink`, `aboutLink`). Gym, event and store test-id files are removed with their features.
