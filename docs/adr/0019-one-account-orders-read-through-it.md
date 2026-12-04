# ADR-0019: One BJJ Éire account; orders are read only through it

- **Status:** Accepted; extended by [ADR-0023](0023-platform-athlete-identity.md) (the account becomes the platform athlete account)
- **Date:** 2026-11-29
- **Applies to:** the `account` package (formerly `competitor`), `config.SecurityConfig`, `config.IssuerAwareAuthoritiesConverter`, `config.LocalSignInTokens`, `common.ApiRoutes`, the `order` package; the SPA's `features/account`, `lib/account-auth.ts`; [specs/004-accounts-order-history/](../../specs/004-accounts-order-history/). Amends [ADR-0012](0012-competitor-identity-second-issuer.md) and [ADR-0016](0016-bjjeire-merch-guest-checkout.md). Supersedes [ADR-0018](0018-order-access-key-kept-until-confirmed.md).

## Context

ADR-0012 gave members of the public a second token issuer, for one purpose:
entering BJJ Éire competitions. The account it created was a competitor
account. It held competitor details (date of birth, belt, nationality) from
the first save, and it had nothing to do with the shop.

ADR-0016 then sold merch to guests only, and ADR-0018 kept a 256-bit order
key so a guest could read their order from a link in the confirmation mail.

The owner wants one account that keeps both a person's competition sign-ups
and their merch orders, and orders that do not depend on a secret link in a
mail. Nothing is live: there are no real accounts, orders or mails to carry
over.

## Decision

**One account.** The competitor account becomes the BJJ Éire account.

- The `competitor` package, routes (`/api/v1/competitor/me…`), collections
  (`Competitor`, `DeletedCompetitor`), authority (`ROLE_COMPETITOR`), config
  (`bjjeire.competitor-auth`, `bjjeire.competitor-directory`) and SPA names are
  renamed to `account`: `/api/v1/account/me…`, `Account`, `DeletedAccount`,
  `ROLE_ACCOUNT`, `bjjeire.account-auth`, `bjjeire.account-directory`. The
  local sign-in route is `/api/v1/local-sign-in/account` (ADR-0014).
- The account needs only basic details (first and last name; the verified
  email comes from the token). Competitor details are an optional
  sub-document, asked for at the first competition sign-up.
- Account routes are reachable while `BjjEireCompetitions` **or** `Merch` is
  on, and answer 404 before authentication while both are off. Registration
  routes keep `BjjEireCompetitions`.
- **Fail-closed start:** outside the `local` profile, the API refuses to
  start while either flag is on and the account issuer is the all-zero
  placeholder.

**Sign-in by email code only (amends ADR-0012).** The External ID tenant
offers email one-time passcode as the only method. Because the tenant can
issue a token only to someone who proved control of the address, the
account issuer's `email` claim is trusted as verified. A token with no
`email` claim gives an account with no verified email. The two issuers stay
separate: an organiser token is never an account token, and the reverse.

**Checkout may carry an account token (amends ADR-0016).** `POST
/api/v1/order` takes no token (a guest) or a valid account token; a token
that is present but invalid answers 401 and is never treated as a guest.

**Orders are read only through the account (supersedes ADR-0018).**
`MerchOrder.accessKey`, `OrderAccessKeys`, `X-Order-Key`, `GET
/api/v1/order/{id}` and the guest `POST /api/v1/order/{id}/checkout` are
removed. An order is linked to an account by `accountId` (placed signed in)
or by email (a guest order whose email equals the account's verified email,
ignoring case and surrounding spaces), computed at read time. Every order
mail links to `/account/orders/{id}`. The return page after payment reads
`GET /api/v1/order/checkout-status?session=` by the Stripe Checkout session
id, which returns the order number and payment state only.

**Released orders.** Deleting an account sets `releasedAt` and removes
`accountId` on every linked order. A released order keeps its accounting
retention, stays actionable by the organiser, and is never linked to any
account again, whatever its email.

**Inactivity.** An account with no sign-in for 3 years is warned by mail,
and deleted 30 days later through the same path, unless it has an open
competition sign-up or an undispatched paid order.

## Consequences

- A shopper keeps their order history in one place, and a lost mail no
  longer means a lost order. Guest orders appear in an account with no claim
  step, because linking is computed when the orders are read.
- Verified email is guaranteed by the tenant's sign-in method, not checked
  per account. If the tenant ever offers a method that does not prove the
  email, guest orders could be shown to the wrong person: keep email
  one-time passcode the only method, in `bjjeire-terraform-azurerm-aks`.
- Reintroducing an order key, or a status route keyed by order id, would
  create a second way to read an order that bypasses the account; ObjectIds
  are partly predictable. Use the Stripe session id for anything a signed-out
  shopper needs after paying.
- Re-linking a released order to a new account with the same email would
  break "deleted means deleted" for the person. The release marker exists to
  prevent exactly that.
- The renames are deliberate API breaks, listed in
  `contracts/openapi-accepted-breaks.txt` in the pull request that makes
  them (ADR-0002).

## Alternatives considered

- **Keep internal `competitor` names and rename only the copy.** Cheaper
  now, but every later change would read "competitor" for a shopper's
  account. The rename is free while nothing is live.
- **Copy `accountId` onto matching guest orders at sign-in.** A claim job
  that must also undo itself when the email changes. Read-time linking has
  fewer states and the same result.
- **Keep the order key for the return page.** A second access mechanism to
  secure and test for one page; the Stripe session id already serves it.
- **Email and password sign-in with verification.** Keeps password storage
  and a reset flow; rejected by the owner (spec clarification, 2026-11-29).
