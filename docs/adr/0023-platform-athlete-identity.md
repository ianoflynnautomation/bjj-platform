# ADR-0023: A platform-wide athlete identity; the athlete–organisation index in the control plane

- **Status:** Accepted (2026-12-04, #330); applied in part by spec 007
- **Applied in spec 007 (2026-12-30):** the existing account issuer is kept as the athlete sign-in, and an athlete token maps to `ROLE_ACCOUNT` and nothing else (`#9131`, `#9133`). Still open: the `api://bjjeire-athlete` audience, which stays a setting (`ACCOUNT_AUDIENCE`) until an athlete app registration with that URI exists in the External ID tenant (terraform takes it as `competitor_api_audience`; the registrations in that repo are the workforce ones), and the control plane's athlete index.
- **Date:** 2026-12-04
- **Applies to:** the `account` package (the account becomes the athlete account), `config.SecurityConfig` and `config.IssuerAwareAuthoritiesConverter` in the tenant API, the control plane's athlete index (ADR-0021), the platform athlete app registration in `bjj-platform-terraform-azurerm-aks`; [specs/005-bjj-gym-platform/](../../specs/005-bjj-gym-platform/spec.md) research R4, FR-060, FR-061. Extends [ADR-0012](0012-competitor-identity-second-issuer.md) and [ADR-0019](0019-one-account-orders-read-through-it.md).

## Context

Today one Entra External ID tenant signs in BJJ Éire's account holders
(ADR-0012). The account serves competitions and merch, and the email claim is
the verified email (ADR-0019).

The owner chose one platform-wide athlete sign-in (spec 005, Q2): an athlete
who trains at one gym and competes at another uses one login, and each gym sees
only its own members.

## Decision

**The existing account issuer becomes the platform athlete identity.**

- **One issuer for every organisation.** One Entra External ID tenant, in the
  EU, holds only the sign-in identity: email, display name and the `oid`
  subject. Every tenant API trusts it, with the audience
  `api://bjjeire-athlete`.
- **Each tenant keeps its own athlete records** (member, competitor, buyer),
  keyed by `oid`, in its own database (ADR-0022). Nothing about an athlete's
  membership, sign-ups or orders is stored with the identity.
- **The control plane keeps an index** of which athlete `oid` has joined which
  organisation, with no other data. The athlete hub (sub-record 011) reads it to
  know which tenants to ask.
- **Unchanged from ADR-0012:** an athlete token never gets an authority. A
  tenant maps it to `ROLE_ACCOUNT` and nothing else, and staff and operator
  authorities come only from their own issuers (ADR-0024, ADR-0021).

## Consequences

- An athlete signs in once and is recognised by every organisation they join.
- A US athlete's sign-in identity sits in the EU tenant while their gym data
  stays in the US region (FR-026). That is accepted because the identity record
  is minimal, and recorded here.
- The athlete–organisation index is the one cross-tenant fact about a person; it
  lives in the control plane, never in a tenant.
- Splitting the identity per organisation later would break the athlete hub and
  every cross-gym sign-up.

## Alternatives considered

- **An identity per organisation.** Rejected by the owner (Q2).
- **Keycloak per region.** Self-run and stateful in every region.
- **Auth0 or Clerk.** A new vendor and a cost per active user.
