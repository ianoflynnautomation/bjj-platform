# Traceability: platform

Requirement issues are defined in [spec.md](spec.md). Narrative SSOT:
[specs/features/platform.md](../../features/platform.md). API paths are under
`src/bjjeire-api/src/{test,main}/java/com/bjjeire/api/`; SPA paths under `src/bjjeire-app/src/`.

| Issue | Layer | Test path | Implementation path |
| ----- | ----- | --------- | ------------------- |
| `#9001` | T3 SPA (owner) | `components/layout/__tests__/use-nav-items.unit.test.tsx` | `components/layout/navigation/use-nav-items.ts` |
| `#9001` | T3 SPA | `components/layout/__tests__/footer.unit.test.tsx` (quick links follow the navigation) | `components/layout/footer` |
| `#9002` | T4 SPA (owner) | `__tests__/app-routes.integration.test.tsx` (`AppRoutes: the retired directory`) | `config/paths.ts` (`legacyRedirects`, `directoryClosed`), `App.tsx`, `config/features.ts` (`DirectoryClosedPage`) |
| `#9002` | T4 SPA | `pages/__tests__/directory-closed-page.integration.test.tsx` (copy and links) | `pages/DirectoryClosedPage.tsx`, `config/content/directory-closed.ts`, `constants/directoryClosedDataTestIds.ts` |
| `#9003` | T6 (owner) | `bjjeire-tests/specs/features/platform.md` (planned) | running images |
| `#9004` | T2 IT (owner) | `web/RetiredDirectoryIT.java` (every method, with and without a token, answers as an address that never existed; not in `/v3/api-docs`) | removed in T055: `web/RetiredDirectoryController`, the four `ApiRoutes` constants, the `SecurityConfig` rule |
| `#9004` | T2 IT | `config/CompetitionFeatureOffIT.shouldTreatRetiredDirectoryWritesLikeAnyUnknownWriteInReadOnlyMode` | `config/ReadOnlyModeFilter` (no exemption left) |
| `#9004` | T1 | `config/CrossCuttingFilterTest.readOnlyModeLetsCompetitionFeatureWritesThroughAndBlocksTheRest` (the retired paths are blocked like any other write) | `config/ReadOnlyModeFilter` |
| `#9004` | T0 | OpenAPI gate | `contracts/openapi-accepted-breaks.txt` |
| `#9005` | T3 SPA (owner) | `__tests__/sitemap.unit.test.ts` | `public/sitemap.xml` |
| `#9005` | T4 SPA | `pages/__tests__/directory-closed-page.integration.test.tsx` (`noindex` meta) | `pages/DirectoryClosedPage.tsx`, `Caddyfile` (`@retiredDirectory` X-Robots-Tag) |
| `#9006` | T4 SPA (owner) | `pages/__tests__/competitions-page.integration.test.tsx` | `pages/CompetitionsPage.tsx`, `features/competitions/hooks/useUpcomingCompetitions.ts`, `features/competitions/components/featured-competitions.tsx`, `features/competitions/components/competitions-page-header.tsx` |
| `#9006` | T4 SPA | `__tests__/app-routes.integration.test.tsx` (`given only Competitions on, when a visitor opens /competitions`) | `config/features.ts` |
| `#9006` | T3 SPA | `components/layout/navigation/__tests__/route-prefetch.unit.test.ts` | `components/layout/navigation/route-prefetch.ts` |
| `#9007` | T4 SPA (owner) | `pages/__tests__/shop-page-merch.integration.test.tsx` | `pages/ShopPage.tsx`, `features/merch/components/shop-page-header.tsx`, `features/merch/components/featured-merch.tsx` |
| `#9008` | T4 SPA (owner) | `__tests__/app-routes.integration.test.tsx` (`AppRoutes: the home address`) | `App.tsx` (`defaultPath`), `config/features.ts` (order) |
| `#9009` | T4 SPA (owner) | `__tests__/app-routes.integration.test.tsx` (`given an old Shop link with a directory search`; `… and a campaign tag`: only the directory's parameters are dropped) | `pages/ShopPage.tsx` |
| `#9010` | T4 SPA (owner) | `pages/__tests__/directory-closed-page.integration.test.tsx` (three themes, links by switch) | `pages/DirectoryClosedPage.tsx` |
| `#9011` | T2 IT (owner) | `web/FeatureFlagIT.java` | `web/FeatureFlag`, `src/main/resources/application.yml` (`bjjeire.feature-flags`) |
| `#9011` | T1 | `web/FeatureFlagServiceTest.shouldOmitUnknownConfigurationKeysFromTheFrontendSnapshot`, `web/FeatureFlagControllerTest` | `web/FeatureFlagServiceImpl` |
| `#9011` | T4 SPA | `features/feature-flags/__tests__/feature-flag-resolve.integration.test.ts` (a stale `Gyms` key is dropped) | `features/feature-flags/definitions.ts` |
| `#9012` | T2 IT (owner) | `config/AcademyKeyMigrationIT.java` | `config/MongoIndexInitializer.rekeyTeamsByName` |
| `#9012` | T2 IT | `account/AccountIT.shouldKeepTheNameOfAnAcademyPickedFromTheRetiredDirectory` | `account/Academy` |
| `#9012` | T1 | `registration/TeamKeysTest`, `competition/AcademyNamesTest` | `registration/TeamKeys`, `competition/AcademyNames` |
| `#9012` | T3 SPA | `features/account/utils/__tests__/profile-form.unit.test.ts` (a saved academy opens as a typed name) | `features/account/utils/profile-form.ts` |
| `#9013` | T2 IT (owner, route) | `competition/AcademySuggestionsIT.java`, `config/CompetitionFeatureOffIT.shouldAnswerNotFoundForAcademySuggestionsWhenTheFeatureIsOff` | `competition/CompetitionController.suggestAcademies`, `competition/AcademySuggestionServiceImpl` |
| `#9013` | T2 IT (owner, input) | `account/AccountIT.shouldRefuseAnAcademyThatNamesADirectoryGym` (with a name, and the gym id alone as old clients sent it), `shouldAcceptATypedAcademyNameOrNoAcademyAndAnOptionalAffiliation` | `account/SaveCompetitorDetailsCommand.AcademyChoice`, `account/AccountServiceImpl.resolveAcademy`, `web/ApiProblems.academyGymRetired` |
| `#9013` | T1 | `account/SaveAccountCommandTest.shouldNeedATypedAcademyName` | `account/SaveCompetitorDetailsCommand.TypedName` |
| `#9013` | T4 SPA (owner, picker) | `pages/__tests__/profile-page.integration.test.tsx` (suggestions, own text, no directory choice, no academy) | `features/account/components/academy-picker.tsx`, `features/competitions/components/academy-name-field.tsx`, `features/competitions/hooks/useAcademySuggestions.ts`, `features/competitions/api/get-academy-suggestions.ts` |
| `#9013` | T0 | `contracts/pact/academy.pact.test.ts`; provider state in `web/PactProviderVerificationIT` (`confirmed sign-ups name academies`) | the route above |
| `#9014` | T2 IT (owner) | `registration/AdminRegistrationIT.shouldRefuseAMergeTargetThatNamesADirectoryGym` | `registration/MergeTeamsCommand`, `registration/RegistrationAdminServiceImpl.mergeTeams` |
| `#9015` | Run-book | `docs/directory-archive.md` § 1–3 | operator |
| `#9016` | Run-book | `docs/directory-archive.md` § 4 | `tools/directory-archive/drop-directory-collections.sh` (refuses without a matching restore check, or when live counts differ from the archive's) |
| `#9140` | T6 (owner) | `bjjeire-tests/specs/features/platform.md` (planned) | running images; mails and Stripe return URLs |
| `#9140` | T2 IT | `order/OrganisationBrandingIT.java` | `common/OrganisationMail`, `common/RetryingMailSender`, `config/BjjEireProperties.publicSiteUrl` |
| `#9141` | T4 SPA (owner) | `pages/__tests__/branding.integration.test.tsx` | `config/branding.ts`, `config/content/index.ts`, `components/layout/navigation/navigation.tsx`, `components/layout/footer.tsx` |
| `#9142` | T3 SPA (owner) | `config/__tests__/runtime-config.unit.test.ts` | `config/runtime-config.ts` |
| `#9142` | T3 SPA | `config/__tests__/brand-literals.unit.test.ts` (no literal organisation name in components or copy) | `config/content/` |
| `#9142` | T2 IT | `config/OrganisationSettingsIT.java` | `config/OrganisationSettingsGuard`, `config/SecurityConfig` |
| `#9142` | T4 SPA | `pages/__tests__/configuration-error.integration.test.tsx` | `bootstrap.tsx`, `pages/ConfigurationErrorPage.tsx` |
| `#9163` | T6 (owner) | `bjjeire-tests/specs/features/platform.md` (planned) | `App.tsx`, `pages/UnavailablePage.tsx` |
| `#9163` | T4 SPA | `__tests__/app-routes.integration.test.tsx` (home and unknown addresses; the behaviour change of `#9008`) | `App.tsx`, `config/paths.ts` |
| `#9150` | T2 IT (owner) | `registration/HoldSweepLockIT.java` | `config/SchedulerLockConfig`, `registration/HoldSweep` and the other four sweeps |
| `#9150` | T1 | `config/ScheduledWorkLockTest.java` | every `@Scheduled` method |
| `#9151` | T1 (owner, allow-list) | `common/PublicCacheCallerTest.java` | `common/ApiCache`; public callers `competition/CompetitionServiceImpl`, `competition/ResultServiceImpl`, `competition/AcademySuggestionServiceImpl`, `product/ProductServiceImpl` |
| `#9151` | T2 IT | `registration/FreshPrivateReadIT.java`, `order/FreshOrderReadIT.java` | admin and account reads of sign-ups and orders |
| `#9152` | T2 IT (owner) | `config/TenantObservabilityIT.java` | `config/TenantObservability`, `application.yml` (`bjjeire.tenant`, structured log field, `otel.resource.attributes`) |
| `#9110` | T2 IT (owner) | `organisation/LocationIT.java` | `organisation/OrganisationServiceImpl`, `organisation/OrganisationAdminController`, `config/MongoIndexInitializer.ensureLocationIndexes` |
| `#9110` | T4 SPA | `pages/__tests__/admin-locations-page.integration.test.tsx` | `pages/AdminLocationsPage.tsx`, `features/organisation/components/locations-panel.tsx`, `features/organisation/components/location-form.tsx` |
| `#9110` | T6 | `bjjeire-tests/specs/features/platform.md` (planned) | running images |
| `#9111` | T2 IT (owner) | `organisation/CompetitionLocationIT.java` | `organisation/LocationGuardImpl`, `competition/CompetitionRules`, `competition/CompetitionServiceImpl` |
| `#9111` | T4 SPA | `pages/__tests__/competition-page.integration.test.tsx`, `pages/__tests__/admin-competitions-page.integration.test.tsx` | `features/competitions/components/competition-details.tsx`, `features/competitions/utils/competition-format.ts`, `utils/dublin-time.ts` |
| `#9111` | T3 SPA | `utils/__tests__/dublin-time.unit.test.ts`, `features/competitions/utils/__tests__/competition-format.unit.test.ts`, `features/competition-admin/utils/__tests__/competition-form.unit.test.ts` | `utils/dublin-time.ts`, `features/competition-admin/utils/competition-form.ts` |
| `#9111` | T6 | `bjjeire-tests/specs/features/platform.md` (planned) | running images |
| `#9112` | T2 IT (owner) | `organisation/LocationIT.java` (`shouldRefuseToCloseALocationThatIsStillInUseAndThenKeepItsHistory`) | `organisation/OrganisationServiceImpl.closeLocation` |
| `#9113` | T2 IT (owner) | `organisation/CompetitionLocationIT.java` | `competition/CompetitionServiceImpl`, `product/ProductServiceImpl` |
| `#9113` | T1 unit | `order/SalesDashboardTest.java` (`shouldTotalADollarPeriodInDollars`, `shouldNotAddCentsOfDifferentCurrenciesTogether`); `registration/RegistrationMailsTest.java` | `order/SalesDashboard`, `registration/RegistrationMails`, `order/OrderMails` |
| `#9113` | T2 IT | `registration/AdminRegistrationIT.java` (`shouldNameTheCurrencyTheSignUpWasChargedIn`) | `registration/AdminRegistrationDto.currency`, `registration/RegistrationAdminServiceImpl` |
| `#9113` | T4 SPA | `pages/__tests__/admin-competitions-page.integration.test.tsx`, `pages/__tests__/admin-shop-products.integration.test.tsx`, `pages/__tests__/admin-page.integration.test.tsx`, `pages/__tests__/admin-shop-dashboard.integration.test.tsx`, `pages/__tests__/basket-checkout.integration.test.tsx`, `pages/__tests__/admin-competition-sign-ups.integration.test.tsx` | `features/organisation/components/hosting-location-field.tsx`, `features/competition-admin/components/competition-form.tsx`, `features/merch-admin/components/product-form.tsx`, `features/competition-admin/components/sign-ups-awaiting-payment.tsx`, `features/merch-admin/components/sales-dashboard.tsx` |
| `#9113` | T6 | `bjjeire-tests/specs/features/platform.md` (planned) | running images |
| `#9130` | T2 IT (owner) | `organisation/OrganisationDataMoveIT.java` | `organisation/OrganisationDataMove` |
| `#9130` | T6 | `bjjeire-tests/specs/features/platform.md` (planned) | running images |
| `#9050` | T2 IT (owner) | `order/OrderLocationIT.java` | `order/OrderServiceImpl.oneLocation`, `product/Product.locationId` |
| `#9050` | T6 | `bjjeire-tests/specs/features/platform.md` (planned) | running images |
| `#9001`–`#9003`, `#9005`–`#9010`, `#9012`, `#9013` | T6 | `bjjeire-tests/specs/features/platform.md` (planned) | running images |
