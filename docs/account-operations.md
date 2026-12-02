# BJJ Éire accounts: sign-in checks before switching on

What must be true of account sign-in before `BjjEireCompetitions` or `Merch` is
switched on in a cluster. The behaviour is in
[specs/features/accounts.md](../specs/features/accounts.md) (User Story 4). The
decision is [ADR-0019](adr/0019-one-account-orders-read-through-it.md), which
amends [ADR-0012](adr/0012-competitor-identity-second-issuer.md).

## Email-code sign-in

Accounts sign in in the Entra External ID tenant with **email one-time
passcode** as the only method (research R2 of
[specs/004-accounts-order-history](../specs/004-accounts-order-history/research.md)).
The code, its length, its 10-minute expiry, single use and the slowing of
repeated wrong codes are the tenant's own behaviour. BJJ Éire neither makes nor
checks a code, so none of it can be tested in this repository or against the
local stack, whose sign-in takes a typed email with no code (ADR-0014).

**Prerequisite.** The tenant, its account API and SPA registrations and the
sign-up and sign-in user flow exist in `bjjeire-terraform-azurerm-aks`
(tasks.md T005, open on 2026-12-01). The flow must offer email one-time passcode
and nothing else, and the access token must carry the `email` claim: the API
treats that claim as the verified email (research R3), and an account without it
sees no guest orders (`#7013`).

**Preview check (`#7016`, `#7017`).** Run once in a preview environment whose
SPA is built with the real `VITE_APP_ACCOUNT_*` values and whose API trusts the
tenant's issuer, with a mailbox you can read:

1. Open `/account/profile` in a fresh private window and choose "Sign in or
   create an account". The popup asks for an email address, then for a code.
   No page anywhere offers a password, "forgot password" or "reset" link.
2. Enter the code from the mail: you are signed in, and a new address is asked
   for its name on Details (`#7016`).
3. Sign out. Sign in again and enter a wrong code: it is refused with a way to
   send a new code. Enter several wrong codes: further attempts are slowed or
   blocked for a while (`#7017`).
4. Request a code and wait more than 10 minutes before entering it: it is
   refused (`#7017`).
5. Sign in with a code, sign out, then enter the same code again: it is refused
   (`#7017`).
6. Call `GET /api/v1/account/me` with the token from step 2: `emailVerified` is
   `true` and `email` is the address you typed, lower-cased.

Record the date, the environment and the result of each step in the pull
request or release note that switches the flag on. A step that fails blocks
switching on: fix the tenant's user flow in terraform, never in the portal by
hand.
