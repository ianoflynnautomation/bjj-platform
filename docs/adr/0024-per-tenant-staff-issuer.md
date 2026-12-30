# ADR-0024: A per-tenant staff issuer with passkeys and one-time links; location-scoped roles; Entra for operators only

- **Status:** Accepted (2026-12-04, #330); applied by spec 007 slices 4 and 5
- **Applied in spec 007 (2026-12-30):** the staff issuer, passkeys and one-time links, the four roles, locations, and local sign-in as its development mode (`#9101`–`#9107`, `#9110`–`#9113`). Two differences until the control plane exists: the organisation's owner creates a support grant in the tenant and the operator signs in with a mailed link, not Entra; and the first owner comes from `bjj-platform.bootstrap.owner-email`, not from provisioning. Every staff sign-in lasts 12 hours (a support session ends with its grant); there is no separate competition-day device.
- **Date:** 2026-12-04
- **Applies to:** new staff identity code in the tenant API (`StaffLogin`, `StaffCredential`, the token endpoint and keys), `config.SecurityConfig`, a shared location guard in `common`, the `Location` and `OrganisationSettings` documents, the SPA's organiser sign-in; [specs/005-bjj-gym-platform/](../../specs/005-bjj-gym-platform/spec.md) research R5, R6, FR-022, FR-025. Supersedes [ADR-0014](0014-local-organiser-sign-in.md)'s scope (local sign-in becomes the staff issuer's development mode). Amends constitution principle V (amendment 1.5.0).

## Context

Today the organiser is one person signed in through the Entra workforce tenant
with the `access_as_writer` scope; a local issuer stands in for it in
development (ADR-0014). A gym on the platform must manage its own staff logins
inside its own environment (spec 005, clarification 2), with roles that can be
limited to some of its locations.

## Decision

**Each tenant API is the issuer for its own staff.**

- **Storage.** Staff logins and credentials live in the tenant's database.
- **Sign-in.** Passkeys (WebAuthn, through Spring Security's passkey support),
  with an emailed one-time link for the first sign-in and as the fallback. No
  passwords are stored.
- **Tokens.** Short-lived JWTs (15 minutes) signed with a per-tenant key held in
  the region's Key Vault, and a rotating refresh cookie: `HttpOnly`,
  `SameSite=Strict`, scoped to the tenant's host. Devices marked for competition
  day get refresh tokens that last 12 hours.
- **Roles.** Owner, manager, coach and front desk. Each is either
  organisation-wide or scoped to a set of locations. A location-scoped role is
  enforced in the security configuration and in services by a shared guard on
  `locationId`.
- **Locations.** One `OrganisationSettings` document and N `Location` documents
  per tenant (address with GeoJSON `[lng, lat]`, country, IANA time zone, ISO
  4217 currency, payment account). Every location-owned record carries a
  `locationId`. Dates are stored in UTC and shown in the location's time zone.
- **First owner.** Created by provisioning from the sign-up email.
- **Operators** sign in to the control plane with Entra only (ADR-0021). Support
  access to a tenant is a time-boxed, audited break-glass grant issued by the
  control plane, never a standing login.
- **Development.** Today's local sign-in (ADR-0014) becomes the staff issuer's
  development mode, with the same refusal to start outside the `local` profile.

## Consequences

- A gym adds, removes and scopes its own staff without asking BJJ Éire.
- Passkeys remove the riskiest part of running our own logins: stored passwords.
- Location scoping is a first-class rule, so a coach at one location cannot see
  another location's members.
- The tenant API now runs an issuer: key rotation, token revocation and the
  passkey ceremony become this codebase's responsibility, with tests at T2.
- Mapping a staff role from the athlete issuer, or keeping a standing operator
  login in a tenant, would undo the separation this ADR relies on.

## Alternatives considered

- **Keycloak with a realm per tenant.** Strong, but a heavy stateful dependency
  in every region.
- **Staff in the athlete issuer.** Rejected by the owner.
- **Passwords with TOTP.** More support burden and more breach risk.
- **Later:** federation to a chain's own Google Workspace or Entra, as an add-on.
