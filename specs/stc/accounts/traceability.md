# Traceability: accounts

Requirement issues are defined in [spec.md](spec.md). Narrative SSOT:
[specs/features/accounts.md](../../features/accounts.md). Only built issues
have rows; `#7016`–`#7034` follow with their slices (`#7018` partly).

| Issue | Layer | Test path | Implementation path |
| ----- | ----- | --------- | ------------------- |
| `#7001` | T2 IT (owner, routes) | `src/bjjeire-api/src/test/java/com/bjjeire/api/config/BjjEireCompetitionFeatureOffIT.java` (`shouldAnswerNotFoundBeforeAuthenticationOnEveryAccountRouteWhileBothFeaturesAreOff`) | `web/AccountFeatureGateFilter`, `common/ApiRoutes.isAccountFeaturePath`, `config/SecurityConfig` |
| `#7001` | T1 unit | `src/bjjeire-api/src/test/java/com/bjjeire/api/web/AccountFeatureGateFilterTest.java` (every flag combination, encoded path) | `web/AccountFeatureGateFilter`, `web/FeatureGateFilter` |
| `#7001` | T1 unit | `src/bjjeire-api/src/test/java/com/bjjeire/api/config/AccountTokenRoutingTest.java` (account tokens reach the account tenant while either flag is on; with only `Merch` on too) | `config/SecurityConfig.accountsEnabled` |
| `#7001` | T3 SPA | `src/bjjeire-app/src/components/layout/__tests__/navigation.unit.test.tsx` (`Account entry point`) | `components/layout/navigation/navigation.tsx` |
| `#7001` | T4 SPA | `src/bjjeire-app/src/__tests__/app-routes.integration.test.tsx` (`AppRoutes: the account`) | `config/features.ts` (`['BjjEireCompetitions', 'Merch']`) |
| `#7001` | T6 | `bjjeire-tests/specs/features/accounts.md` (planned) | running images |
| `#7002` | T4 SPA (owner) | `src/bjjeire-app/src/pages/__tests__/account-page.integration.test.tsx` | `features/account/components/account-tabs.tsx`, `pages/ProfilePage.tsx`, `pages/AccountOrdersPage.tsx`, `config/content/account.ts` |
| `#7002` | T4 SPA | `src/bjjeire-app/src/__tests__/app-routes.integration.test.tsx` (sign-ups follow `BjjEireCompetitions`, orders follow `Merch`) | `config/features.ts` |
| `#7002` | T4 SPA | `src/bjjeire-app/src/pages/__tests__/account-orders-page.integration.test.tsx` (`… the Orders tab is marked as the current page`, from QA 2026-11-29) | `features/account/components/account-tabs.tsx` |
| `#7002` | T6 | `bjjeire-tests/specs/features/accounts.md` (planned) | running images |
| `#7003` | T2 IT (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/account/AccountIT.java` (`shouldCreateAnAccountFromBasicDetailsAloneWithNoCompetitorDetails`, `shouldTrimTheNamesAndRefuseOnesLongerThanSixtyCharacters`) | `account/AccountServiceImpl.saveOwn`, `account/SaveAccountCommand`, `account/Account` |
| `#7003` | T1 unit | `src/bjjeire-api/src/test/java/com/bjjeire/api/account/SaveAccountCommandTest.java` (`shouldAcceptBasicDetailsWithNoCompetitorDetails`, `shouldRequireBothNamesAndADateOfBirthInCompetitorDetails`) | `account/SaveAccountCommand`, `account/SaveCompetitorDetailsCommand` |
| `#7003` | T3 SPA | `src/bjjeire-app/src/features/account/utils/__tests__/profile-form.unit.test.ts` (`given basic details only…`, `given an account without competitor details…`) | `features/account/utils/profile-form.ts` |
| `#7003` | T4 SPA | `src/bjjeire-app/src/pages/__tests__/profile-page.integration.test.tsx` (`given a visitor with no account yet…`) | `pages/ProfilePage.tsx`, `features/account/components/profile-form.tsx` |
| `#7003` | T0 Pact | `src/bjjeire-app/src/contracts/pact/account.pact.test.ts` (`PUT … with basic details only`) | `account/AccountController` |
| `#7003` | T6 | `bjjeire-tests/specs/features/accounts.md` (planned) | running images |
| `#7004` | T4 SPA (owner) | `src/bjjeire-app/src/pages/__tests__/sign-up-page.integration.test.tsx` (`given an account without competitor details…`) | `features/account/components/competitor-details-step.tsx`, `pages/SignUpPage.tsx` |
| `#7004` | T2 IT | `src/bjjeire-api/src/test/java/com/bjjeire/api/account/AccountIT.java` (`shouldBeCompleteOnlyOnceTheCompetitorDetailsHoldEverythingASignUpNeeds`, `shouldKeepTheStoredCompetitorDetailsWhenASaveCarriesBasicDetailsOnly`) | `account/Account.isProfileComplete`, `account/CompetitorDetails` |
| `#7004` | T1 unit | `src/bjjeire-api/src/test/java/com/bjjeire/api/account/SaveAccountCommandTest.java` (`shouldCallAnAccountCompleteOnlyWithNamesAndCompetitorDetails…`) | `account/Account`, `account/CompetitorDetails` |
| `#7004` | T2 IT and T1 unit | existing eligibility and sign-up tests, unchanged: `registration/RegistrationIT.java` (T2), `registration/EligibilityTest.java` (T1, moved) | `registration/RegistrationServiceImpl.getEligibleDivisions`, `registration/Eligibility`, `registration/EligibleDivisionController` |
| `#7004` | T6 | `bjjeire-tests/specs/features/accounts.md` (planned) | running images |
| `#7006` | T4 SPA (owner) | `src/bjjeire-app/src/pages/__tests__/basket-checkout.integration.test.tsx` (`given a signed-in account holder, when the checkout opens…`, `given a signed-in holder who has not finished their account…`) | `features/merch/hooks/useCheckoutAccount.ts`, `features/merch/components/checkout-form.tsx` (`initialDetails`, `emailLocked`), `pages/CheckoutPage.tsx`, `lib/api-client.ts` (`optionalAccountToken`) |
| `#7006` | T6 | `bjjeire-tests/specs/features/accounts.md` (planned) | running images |
| `#7007` | T2 IT (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/order/AccountOrderIT.java` (`shouldMakeAnOrderPlacedSignedInBelongToTheAccountWithItsEmailWhetherOrNotItIsPaid`, `shouldRefuseAnInvalidOrOrganiserTokenAndCreateNothing`) | `order/OrderController.createOrder`, `order/OrderServiceImpl.create`, `config/SecurityConfig.guestOrAccountHolder`, `account/AccountService.findId` |
| `#7008` | T2 IT (owner) | `AccountOrderIT.java` (`shouldListTheAccountsOrdersNewestFirstAndOfferPaymentOnlyWhileTheHoldLasts`, `shouldReturnTheSameStripePageWhileTheHoldLastsAndSayWhenItHasEnded`) | `order/AccountOrderController`, `OrderServiceImpl.listForAccount`, `resumeForAccount`, index `ix_order_account_created` |
| `#7008` | T4 SPA | `src/bjjeire-app/src/pages/__tests__/account-orders-page.integration.test.tsx` (list, empty, more than one page, return to payment) | `pages/AccountOrdersPage.tsx`, `features/merch/hooks/useOwnOrders.ts` |
| `#7008` | T6 | `bjjeire-tests/specs/features/accounts.md` (planned; seeded `shopper@` order) | running images |
| `#7009` | T2 IT (owner) | `AccountOrderIT.java` (`shouldShowALinkedOrdersItemsAmountsDeliveryStatusTrackingAndRefund`: dispatch and tracking, then a pending refund) | `OrderServiceImpl.getForAccount`, `order/AccountOrderDto` |
| `#7009` | T4 SPA | `account-orders-page.integration.test.tsx` (`given a linked order…` with its total and address text, `given a refunded order…`) | `pages/AccountOrderPage.tsx`, `features/merch/components/order-details.tsx` |
| `#7009` | T0 Pact | `src/bjjeire-app/src/contracts/pact/order.pact.test.ts` (`GET /api/v1/account/orders/{id}`, `GET /api/v1/account/orders`); provider state `an account holder with a confirmed order is signed in` | `order/AccountOrderController` |
| `#7009` | T6 | `bjjeire-tests/specs/features/accounts.md` (planned) | running images |
| `#7010` | T2 IT (owner) | `AccountOrderIT.java` (`shouldAnswerAnotherAccountsOrderAGuestOrderAndAnUnknownIdWithTheSameNotFound`, `shouldOfferNoGuestReadOrResumeOfAnOrder`, `shouldNoLongerAllowAnOrderKeyHeaderFromTheBrowser`); `account/AccountPrivacyIT.java` (no route takes an account id) | `OrderServiceImpl.linked`, `linkedTo` |
| `#7010` | T4 SPA | `account-orders-page.integration.test.tsx` (`given an order that is not linked…`) | `pages/AccountOrderPage.tsx` |
| `#7011` | T2 IT (owner) | `AccountOrderIT.java` (`shouldTakeAGuestOrderWithNoTokenAndLinkItToNoAccount`, `shouldTellTheReturnPageOnlyTheOrderNumberAndPaymentStateBySession`, `shouldSayNotPaidForAnExpiredCheckoutAndNotFoundForAnUnknownOrOldSession`); `config/MerchRouteAuthorizationIT.java` | `OrderController.getCheckoutStatus`, `OrderServiceImpl.checkoutStatus`, `CheckoutPaymentState`, index `ix_order_checkoutSessionId` |
| `#7011` | T4 SPA | `src/bjjeire-app/src/pages/__tests__/checkout-complete-page.integration.test.tsx`; `basket-checkout.integration.test.tsx` (guest checkout, return to payment from the basket) | `pages/CheckoutCompletePage.tsx`, `features/merch/hooks/useCheckoutStatus.ts`, `pages/BasketPage.tsx`, `features/merch/utils/open-checkout.ts` |
| `#7011` | T6 | `bjjeire-tests/specs/features/accounts.md` (planned) | running images |
| `#7012` | T2 IT (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/order/GuestOrderLinkIT.java` (`shouldListGuestOrdersUnderTheVerifiedEmailIncludingThosePlacedBeforeTheAccountExisted`); `seeder/SeederIT.java` (the seeded guest order) | `order/OrderServiceImpl.linkedTo`, `account/AccountServiceImpl.findOrderOwner`, `account/AccountOrderOwner`, index `ix_order_guest_email_created` (`config/MongoIndexInitializer`), `seeder/data-test/orders/acceptance-orders.json` (`BJE-20260110-GUEST1`) |
| `#7012` | T6 | `bjjeire-tests/specs/features/accounts.md` (planned) | running images |
| `#7013` | T2 IT (owner, API) | `GuestOrderLinkIT.java` (`shouldListOnlyOwnedOrdersAndSayTheEmailIsUnverifiedWhenTheTokenHasNoEmail`) | `account/AccountDto.emailVerified`, `account/AccountServiceImpl.findRefreshed`, `order/OrderServiceImpl.linkedTo` |
| `#7013` | T4 SPA (owner, the notice) | `src/bjjeire-app/src/pages/__tests__/account-orders-page.integration.test.tsx` (`Account orders and the verified email (#7013)`) | `pages/AccountOrdersPage.tsx` (`UnverifiedEmailNotice`), `config/content/account.ts` (`orders.unverifiedEmail`), `types/account.ts` |
| `#7013` | T0 | `src/bjjeire-app/src/contracts/pact/account.pact.test.ts` (`emailVerified`) | `account/AccountDto` |
| `#7014` | T2 IT (owner) | `GuestOrderLinkIT.java` (`shouldMatchIgnoringLetterCaseAndSurroundingSpacesButNotDotsOrPlusTags`) | `account/AccountIdentity.from` (lower-cased, trimmed), `order/OrderServiceImpl.create` (order email lower-cased, trimmed) |
| `#7015` | T2 IT (owner) | `GuestOrderLinkIT.java` (`shouldKeepOwnedOrdersAndFollowTheNewEmailForGuestOrdersAfterTheEmailChanges`) | `account/AccountServiceImpl.findRefreshed` |
| `#7018` | T2 IT (mails, partly) | `AccountOrderIT.java` (`shouldLinkTheConfirmationMailToTheOrderInTheAccount`), `OrderWebhookIT.java`, `OrderAdminIT.java` (dispatch, cancellation, refund mails link to `/account/orders/{id}`) | `order/OrderMails.accountLink`, `viewYourOrder` |

Not a requirement issue: the start-up check of tasks.md T012 (ADR-0019, research R2) is
`src/bjjeire-api/src/test/java/com/bjjeire/api/config/AccountIssuerGuardTest.java` → `config/AccountIssuerGuard`.
The local account sign-in path the SPA posts to is pinned in `config/LocalSignInIT.java` (`signInAccount`).
The rename's index retirement (sign-up indexes keyed on the old `competitorId`, `#5020`) is `config/LegacyCollectionDropIT.java` (`shouldRetireTheSignUpIndexesKeyedOnTheOldCompetitorIdSoTwoAccountsCanEnterTheSameDivision`) → `config/MongoIndexInitializer.RETIRED_COMPETITOR_REGISTRATION_INDEXES`.
