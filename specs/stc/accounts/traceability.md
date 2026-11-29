# Traceability: accounts

Requirement issues are defined in [spec.md](spec.md). Narrative SSOT:
[specs/features/accounts.md](../../features/accounts.md). Only built issues
have rows; `#7006`–`#7034` follow with their slices.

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

Not a requirement issue: the start-up check of tasks.md T012 (ADR-0019, research R2) is
`src/bjjeire-api/src/test/java/com/bjjeire/api/config/AccountIssuerGuardTest.java` → `config/AccountIssuerGuard`.
The local account sign-in path the SPA posts to is pinned in `config/LocalSignInIT.java` (`signInAccount`).
The rename's index retirement (sign-up indexes keyed on the old `competitorId`, `#5020`) is `config/LegacyCollectionDropIT.java` (`shouldRetireTheSignUpIndexesKeyedOnTheOldCompetitorIdSoTwoAccountsCanEnterTheSameDivision`) → `config/MongoIndexInitializer.RETIRED_COMPETITOR_REGISTRATION_INDEXES`.
