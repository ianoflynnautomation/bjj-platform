# Quickstart: validating BJJ Éire Accounts and Order History

These are manual checks, one per story, against the local stack. The automated proof is the tests named in `specs/stc/accounts/traceability.md` once built. Routes are in [contracts/contract.yaml](contracts/contract.yaml), shapes in [data-model.md](data-model.md).

## Prerequisites

- **Stack:** the local stack on the Mac (`README.md`), with `SEED_DATASET=test`. Reseed and restart the API after each slice.
- **Sign-in:** the local account sign-in (ADR-0014): type an email and you are signed in with it as a verified email. The real tenant's email code is checked separately in the preview environment (story 4, step 4).
- **Seeded:**
  - `medallist@acceptance.bjjeire.test`, with competitor details and medals;
  - `shopper@acceptance.bjjeire.test`, with no competitor details, one owned order and one guest order.
- **Flags:** each story names its own. Restart the API after changing them.

## 1. One account (US1)

1. Set `FEATURE_MERCH=true` and `FEATURE_BJJEIRE_COMPETITIONS=false`. The account icon is in the header. Sign in as a new email: you are asked for first and last name only. The account shows Details and Orders, but no Sign-ups (`#7001`–`#7003`).
2. Set both flags false. There is no icon, `/account/profile` lands on the default page, and `GET /api/v1/account/me` answers 404 (`#7001`).
3. Set `FEATURE_BJJEIRE_COMPETITIONS=true`. As the new account, start a sign-up for `acceptance-open`: you are asked for competitor details first, then you return to the division choice (`#7004`).
4. Search the SPA for the word "competitor" in labels: none outside the competition sign-up (`#7002`).

## 2. Orders while signed in (US2)

1. With Merch on, sign in as `shopper@…` and open checkout. The email is filled in and read-only, and the name is filled in and editable (`#7006`).
2. Place an order (Stripe test mode, `docs/stripe-local.md`). It appears at once in Orders as awaiting payment, with "Return to payment". Pay it, and it shows as confirmed (`#7007`, `#7008`).
3. Open it: items, sizes, amounts, delivery details and status are shown (`#7009`).
4. As another account, request `GET /api/v1/account/orders/{that id}`: 404, the same as a random id (`#7010`).
5. Sign out and buy again: there is no sign-in step. The return page shows only the order number and payment state, with "View your order" (`#7011`).

## 3. Guest orders by verified email (US3)

1. As a guest, buy with `NEW.Person@example.ie `. Then sign in as `new.person@example.ie`: the order is listed (`#7012`, `#7014`).
2. Sign in as `newperson@example.ie`: it is not listed (`#7014`).
3. Through the API with a token that has no `email` claim (an IT fixture), only owned orders come back, and `emailVerified` is false (`#7013`).

## 4. Email-code sign-in and mail links (US4)

1. Mark the seeded owned order dispatched as the organiser. Mailpit (`127.0.0.1:8025`) shows the dispatch mail with "View your order" linking to `/account/orders/{id}` (`#7018`).
2. Open that link signed out: sign-in comes first, then the order. Signed in as another email, you are told the order is not in this account (`#7018`).
3. Confirm that no mail contains `#key=` and that `GET /api/v1/order/{id}` no longer exists (FR-014).
4. **Preview environment only**, with the real External ID tenant: sign in with an email and the code from its inbox. A wrong code, an expired code (after 10 minutes) and a reused code are refused (`#7016`, `#7017`).

## 5. Deletion (US5)

1. As `shopper@…`, with a paid undispatched order, choose "Delete my account". The warning lists what is erased and what is kept, and for how long. Confirm it, and you are signed out (`#7021`, `#7022`).
2. As the organiser, both orders are still listed and marked released. Dispatch the open one: the mail goes to the order's email, with no account link (`#7023`, `#7025`).
3. Sign in again as `shopper@…`: the account is new, and Orders is empty (`#7024`). Buy as a guest with that email, then sign in: only the new order is listed (`#7024`).
4. With a confirmed sign-up in an unfinished competition, deletion is refused (`#7027`).

## 6. Download my data (US6)

1. As `medallist@…`, choose "Download my data". The JSON holds the details, the competitor details, every sign-up with payment and medal, and the linked orders. No other competitor's name appears (`#7028`, `#7029`).

## 7. Organiser account tools (US7)

1. At `/admin/accounts`, search the exact `medallist@…` email: its details, sign-ups and orders are shown. A partial email finds nothing (`#7030`).
2. Delete a test account from there: same result as story 5, and the audit log shows `ORGANISER` (`#7031`).
3. With an account token, `GET /api/v1/account/admin?email=…` answers 403. There is no edit control anywhere (`#7032`).

## Inactivity (US5, `#7033`, `#7034`)

Covered by API integration tests with the fixed clock; there is no manual step. Check them in `AccountInactivitySweepIT` once built.

## Automated checks

```bash
cd src/bjjeire-app && npm run lint && npm run typecheck && npm test && npm run test:integration && npm run test:pact
mvn clean verify
```

Acceptance: `/cover-feature accounts` in the `bjjeire-tests` dev container (research R12).
