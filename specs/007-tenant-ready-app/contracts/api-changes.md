# Contract: API changes in 007

Two intended breaks (ADR-0002, `feat!:`): the competition rename (slice 1) and the end of workforce tokens on the tenant API (slice 5). Every other change is additive. Paths below use the new `/api/v1/competition` prefix.

## Slice 1: rename

| Before | After |
|---|---|
| `/api/v1/bjjeire-competition/**` | `/api/v1/competition/**`; the old prefix is **removed** and answers as an address that never existed (`#9161`) |
| Schemas `BjjEireCompetition*Dto`, `*Command` | `Competition*Dto`, `*Command` (same fields) |
| Feature flag `BjjEireCompetitions` | `Competitions` (`#9162`); `Merch` unchanged |

## Slice 4: organisation and locations

| Route | Auth | Notes |
|---|---|---|
| `GET /api/v1/organisation` | public | name, logo, favicon, contact, currency of the default location |
| `GET /api/v1/organisation/admin` | owner | full settings, payment mode |
| `PUT /api/v1/organisation/admin` | owner | name, logo, contact; `version` (409 when stale) |
| `GET /api/v1/organisation/admin/location` | owner, manager (own locations) | |
| `POST /api/v1/organisation/admin/location` | owner | `#9110` |
| `PUT /api/v1/organisation/admin/location/{id}` | owner | |
| `POST /api/v1/organisation/admin/location/{id}/close` | owner | 409 `urn:bjjeire:location-in-use` while a competition is still to come or a paid order is unsent (`#9112`) |

Competition and product commands gain a required `locationId`; their DTOs return it.

## Slice 5: staff

| Route | Auth | Notes |
|---|---|---|
| `POST /api/v1/staff/session/link` | public | `{ email }`; always 202 (no account enumeration); mails a 15-minute sign-in link if the email is an active staff login |
| `POST /api/v1/staff/session/link/redeem` | public | `{ token }` → access token + refresh cookie; first sign-in then registers a passkey |
| `POST /api/v1/staff/session/passkey/options` | public | WebAuthn authentication options |
| `POST /api/v1/staff/session/passkey` | public | assertion → access token + refresh cookie |
| `POST /api/v1/staff/session/refresh` | refresh cookie | rotates; reuse of a rotated token revokes the session family |
| `DELETE /api/v1/staff/session` | staff | signs out |
| `POST /api/v1/staff/me/passkey/options`, `POST /api/v1/staff/me/passkey`, `DELETE /api/v1/staff/me/passkey/{id}` | staff | register or remove a device |
| `GET`, `POST /api/v1/staff/admin/login`; `PUT`, `DELETE /api/v1/staff/admin/login/{id}`; `POST /api/v1/staff/admin/login/{id}/invite` | owner | `#9101`, `#9104` (409 `urn:bjjeire:last-owner`), `#9105` |
| `GET`, `POST /api/v1/staff/admin/support-grant`; `POST /api/v1/staff/admin/support-grant/{id}/end` | owner | `#9106`; `endsAt` ≤ `startsAt` + 8 h |
| `GET /api/v1/staff/me` | staff | added in build: the signed-in login (or support grant), its role, locations and passkeys |
| `GET /api/v1/staff/admin/support-grant/{id}/action` | owner | added in build: the grant's audit record (`#9106`) |
| `DELETE /api/v1/staff/admin/login/{id}/passkey/{passkeyId}` | owner | added in build: the spec's lost-device edge case |

**Access token** (JWT, ES256, 15 min): `iss` = the organisation's URL, `aud` = `bjjeire-staff`, `sub` = staff login id, `role`, `loc` (location ids or `*`), `sv`, and `grant` under support access.

**Authorization of existing admin routes** (spec FR-001a; `#9102`, `#9103`, `#9107`):

| Route family | Owner | Manager (own locations) | Coach (own locations) | Front desk (own locations) |
|---|---|---|---|---|
| `/api/v1/competition/admin/**`, create, edit, publish, cancel, finish | ✓ | ✓ | read only | — |
| `/api/v1/competition/{id}/registration/**` (list, CSV, move, cancel) | ✓ | ✓ | list only, personal details, amounts and Stripe account blanked | list only, personal details, amounts and Stripe account blanked |
| `/api/v1/competition/{id}/division/{id}/result`, `team-merge` | ✓ | ✓ | ✓ | — |
| `/api/v1/product/admin/**` | ✓ | ✓ | — | — |
| `/api/v1/order/admin/**` list, detail | ✓ | ✓ | — | ✓, contact details blanked except delivery name and address; amounts and Stripe account blanked |
| `/api/v1/order/admin/{id}/dispatch` | ✓ | ✓ | — | ✓ |
| `/api/v1/order/admin/{id}/refund`, competition refunds | ✓ | ✓ | — | — |
| `/api/v1/order/admin/summary`, `/dashboard`, competition summary (money figures) | ✓ | own locations | — | — |
| `/api/v1/order/admin/settings`, `/api/v1/account/admin/**`, `/api/v1/organisation/admin/**` (write), `/api/v1/staff/admin/**`, payments | ✓ | — | — | — |

Refused calls answer 403 `urn:bjjeire:forbidden` with a reason (`role` or `location`). Workforce (Entra) tokens are no longer accepted by the tenant API from this slice.

## Slice 6: payments

| Route | Auth | Notes |
|---|---|---|
| `GET /api/v1/organisation/admin/payments` | owner | mode, payees, fee (basis points), connection state |
| `POST /api/v1/organisation/admin/payments/onboarding` | owner | `{ locationId? }` → Stripe onboarding URL (`#9120`) |
| `PUT /api/v1/organisation/admin/payments/mode` | owner | `{ mode, confirm: true }` (`#9125`) |
| `POST /api/v1/stripe/connect-webhook` | Stripe signature | **interim until 008** (research R10): verifies, then hands the event id to the internal route's processing |
| `POST /internal/v1/stripe-events` | platform service token (mesh only) | `{ eventId, account }`; fetches the event from Stripe and processes it idempotently. Unused by callers until 008 |

Sign-up and order payments add `stripeAccount` and `applicationFeeCents` to their admin DTOs. `GET /api/v1/organisation` returns `feeBasisPoints` for the settings page.
