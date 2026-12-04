# Contract: SPA routes and runtime config in 007

## SPA routes

| Path | Who | Slice | Spec |
|---|---|---|---|
| `/competitions/**`, `/shop/**`, `/account/**` | unchanged for visitors and athletes | 1 | `#9160` |
| `/admin/**` | staff, by role: tabs and actions follow FR-001a; a tab a role cannot use is hidden and its address shows a "not allowed" page | 5 | `#9102`, `#9103` |
| `/staff/sign-in` | public | 5 | sign in with a passkey, or ask for an emailed link |
| `/staff/sign-in/link?token=` | public | 5 | redeem a link; first sign-in registers a passkey |
| `/admin/staff` | owner | 5 | invite, change, remove staff; support grants |
| `/admin/locations` | owner (manager read-only, own locations) | 4 | add, change, close locations |
| `/admin/settings` | owner | 4, 6 | organisation name, logo, contact; payments: mode, onboarding per payee, fee shown |

The organiser's Microsoft sign-in (`lib/admin-auth.ts`) is replaced by the staff sign-in in slice 5; `lib/account-auth.ts` (athletes) is unchanged.

## `/config.json` (slice 2, ADR-0026)

Served by Caddy, rendered at container start from environment variables. Public; no secret.

| Key | Env (Helm values) | Today's `VITE_APP_*` |
|---|---|---|
| `apiUrl` | `APP_API_URL` | `API_URL` (origin in front of `/api/v1`; empty when the page and the API share a host) |
| `appUrl` | `APP_URL` | `APP_URL` |
| `organisationName` | `APP_ORGANISATION_NAME` | (hard-coded "BJJ Éire") |
| `logoUrl`, `faviconUrl` | `APP_LOGO_URL`, `APP_FAVICON_URL` | (bundled) |
| `contactEmail` | `APP_CONTACT_EMAIL` | `CONTACT_EMAIL` |
| `athleteClientId`, `athleteAuthority`, `athleteScope` | `APP_ATHLETE_*` | `ACCOUNT_*` |
| `staffIssuer` | `APP_STAFF_ISSUER` | `MSAL_*` (removed in slice 5) |
| `socialInstagramUrl`, `socialFacebookUrl`, `githubUrl` | `APP_SOCIAL_*`, `APP_GITHUB_URL` | same names |
| `cfBeaconToken` | `APP_CF_BEACON_TOKEN` | `CF_BEACON_TOKEN` |
| `localSignIn` | `APP_LOCAL_SIGN_IN` | `LOCAL_SIGN_IN` |

The SPA validates it with the existing Zod schema before rendering. A missing required key or invalid value shows an error page and renders nothing else (`#9142`). Without `/config.json` (Vite dev server, tests) the schema reads `import.meta.env` as today.

## API organisation settings (slice 2)

`bjjeire.organisation.slug`, `.name`, `.public-url`, `.mail-sender-name`, `.contact-email`; `bjjeire.tenant` (observability); `bjjeire.platform-fee.basis-points` (default 0, slice 6). Outside the `local` profile the API refuses to start if a required one is missing.
