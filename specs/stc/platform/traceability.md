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
| `#9011` | T2 IT (owner) | `web/FeatureFlagIT.java` | `web/FeatureFlag`, `src/main/resources/application.yml` (`bjj-platform.feature-flags`) |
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
| `#9152` | T2 IT (owner) | `config/TenantObservabilityIT.java` | `config/TenantObservability`, `application.yml` (`bjj-platform.tenant`, structured log field, `otel.resource.attributes`) |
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
| `#9180` | Name check (owner) | `bjjeire-deploy/scripts/check-platform-name.sh`, run by the `platform-name` job in `bjjeire-deploy/.github/workflows/ci.yml` (written, slice 1); `bjjeire-gitops/scripts/check-platform-name.sh`, run by the `platform-name` job in `bjjeire-gitops/.github/workflows/yaml-lint.yaml` and the `name` check of `scripts/validate.sh` (written, slice 3); `bjjeire-tests/scripts/check-platform-name.sh` as `npm run check:platform-name`, run by the `lint` job in `bjjeire-tests/.github/workflows/ci.yml` (written, slice 5) | the renamed deploy, gitops and tests repos; allow lists `scripts/check-platform-name.allow` |
| `#9181` | Name check (owner) | the same scripts as `#9180`; review against `specs/009-bjj-platform-rename/data-model.md` | renamed folders, Flux objects, charts, labels, alerts and dashboards |
| `#9181` | Terraform test | `bjjeire-terraform-azurerm-aks/tests/naming_unit.tftest.hcl` runs `platform_resources_default_to_bjj_platform_names` and `api_audience_keeps_the_bjjeire_identifier_uri` (written, slice 2) | `variables.identity.tf` (`app_registration_name_prefixes`, UAMI prefixes, `app_registration_api_audience_name`), `variables.cloudflare.tf`, `main.app-registrations.tf` (`moved` block), `modules/bjj-platform-app-registrations/main.tf` (audience built from `api_audience_name`) |
| `#9182` | T6 (owner) | `bjjeire-tests/specs/features/platform.md` (existing smoke, competition and merch journeys, run per environment after it moves) | running images on the renamed clusters |
| `#9182` | Run-book | `specs/009-bjj-platform-rename/quickstart.md` step 2.5 (Flux ready) | `bjjeire-gitops/kubernetes/clusters/aks-bjj-platform-<env>-sdc-01` |
| `#9183` | Preview pipeline (owner) | a labelled pull request in `bjj-platform` (T061) | `.github/workflows/pr-env-validation.yml`, `.github/workflows/destroy-ephemeral-env.yml`, `bjjeire-gitops/kubernetes/apps/base/bjj-platform-preview/` |
| `#9184` | Release pipeline (owner) | `bjjeire-deploy` release-please and `publish-chart.yml` run (T011, T016) | `bjjeire-deploy/release-please-config.json` and `.github/workflows/publish-chart.yml` (renamed, slice 1); `bjjeire-gitops/kubernetes/apps/base/bjj-platform/app/ocirepository.yaml` and the three overlay pins, `bjj-platform:0.3.0` (written, slice 3; the tag is published by the slice 1 release) |
| `#9185` | Name check (owner) | tasks.md T050: the app-repo search, then the `#9180` search over `bjjeire-terraform-azurerm-aks` and `bjjeire-tests` (run in slice 4 on 2026-12-08: the app repo is clean apart from `src/bjjeire-app` paths; the terraform repo has only keep-list names; the tests repo waits for slice 5. Output to be recorded in the slice 4 PR) | `.github/workflows/{pr-env-validation,destroy-ephemeral-env,ci-main,acceptance-staging}.yml`, `docker-compose*.yml`, `.env.example`, `.github/scripts/smoke-pre-up.sh`, `bjjeire-tests`, `bjjeire-terraform-azurerm-aks` docs |
| `#9186` | T6 (owner) | `bjjeire-tests/tests/features/platform/platform-rename.ui.acceptance.spec.ts` "visitor should still see BJJ Éire as the organisation after the platform rename" (written, slice 5; `@smoke`, no flag tag, so it runs on dev and staging, T060 and T062; production by hand, T063), oracle `PROFILE_DEFAULTS[*].organisation` in `bjjeire-tests/src/shared/config/profile-defaults.ts` | gitops overlay organisation values |
| `#9186` | Review | before and after comparison of the overlay organisation values (T029, T040; run in slice 3: all 28 values identical, only the key names changed) | `bjjeire-gitops/kubernetes/apps/overlays/*/bjj-platform/` |
| `#9187` | T6 | `bjjeire-tests/specs/features/platform.md` (existing smoke, competition and merch journeys, run per environment after it moves) | running images on `aks-bjj-platform-<env>-sdc-01`, namespace `bjj-platform-app` |
| `#9187` | Run-book (owner) | `specs/009-bjj-platform-rename/quickstart.md` step 2.5 per environment | terraform `rg-bjj-platform-<env>-sdc-01`, `aks-bjj-platform-<env>-sdc-01`; namespace `bjj-platform-app`; database `bjj_platform_<env>` |
| `#9187` | Terraform test | `bjjeire-terraform-azurerm-aks/tests/identity_unit.tftest.hcl` runs `workload_identity_subjects_name_the_platform_namespace` and `federated_credential_subjects_use_immutable_format_for_app_repo` (written, slice 2) | `main.identity.tf` (`fic_subject_bjj_platform_{api,seeder}`, `fic_name_*`), `variables.identity.tf` (`gha_pr_env_*_repo` defaults) |
| `#9188` | T2 IT (owner) | `config/OrganisationSettingsIT.java` `shouldRefuseToStartWhenOnlyTheOldSettingNamesAreSet`, `shouldStartAndPresentTheOrganisationFromThePlatformSettingNames` (written, slice 4) | `config/OrganisationSettingsGuard`, `config/BjjEireProperties`, `src/main/resources/application.yml` (`bjj-platform` prefix) |
| `#9101` | T2 IT (owner) | `staff/StaffSignInIT.java` (10 cases) | `staff/StaffSessionServiceImpl`, `StaffAdminServiceImpl`, `StaffPasskeys`, `StaffLinks`, `StaffSessions`, `StaffTokens`, `StaffRefreshCookie`, `config/RoutingJwtDecoder` |
| `#9101` | T4 SPA | `pages/__tests__/staff-sign-in.integration.test.tsx`, `pages/__tests__/admin-staff.integration.test.tsx` (invite), `lib/__tests__/staff-auth.integration.test.ts` | `lib/staff-auth.ts`, `lib/webauthn.ts`, `features/staff/components/{staff-sign-in-panel,staff-link-redeem,staff-panel,staff-login-form}.tsx`, `pages/{StaffSignInPage,StaffSignInLinkPage,AdminStaffPage}.tsx` |
| `#9101` | T6 (planned) | `bjjeire-tests/specs/features/platform.md` staff scenarios (virtual authenticator) | — |
| `#9102` | T2 IT (owner) | `staff/StaffScopeIT.java` (`#9102`, including `shouldCountOnlyTheManagersLocationsOnTheSalesDashboard`: sales, best sellers and stock per location) | `organisation/LocationGuardImpl` (`requireReach`, `reachableCriteria`), the feature services' admin reads and writes, `order/DashboardServiceImpl` |
| `#9103` | T2 IT (owner) | `staff/StaffRoleIT.java` | `config/SecurityConfig` (`staffRules`, `may`), `config/SecurityProblemHandlers` |
| `#9103` | T1 unit | `common/StaffPermissionTest.java` | `common/StaffPermission` |
| `#9103` | T4 SPA | `pages/__tests__/admin-roles.integration.test.tsx` (tabs, not-allowed page, and no control a role cannot use: front desk refunds, coach competition and sign-up changes, manager location changes) | `features/staff/utils/staff-access.ts` (`competitionsManage`, `refunds`, `locationsManage`), `features/admin/components/{admin-tabs,admin-frame,admin-overview}.tsx`, `features/staff/components/not-allowed.tsx`, `pages/{AdminShopPage,AdminCompetitionsPage,AdminCompetitionPage}.tsx`, `features/competition-admin/components/{admin-competition-list,admin-sign-ups}.tsx`, `features/organisation/components/locations-panel.tsx`, `features/merch-admin/components/order-row-actions.tsx` |
| `#9103` | T2 IT | `seeder/SeederIT.shouldSeedOneActiveStaffLoginPerRoleOnlyFromTheTestDatasetAndNeverPruneThem` (one login per role for acceptance) | `seeder/SeederCollection`, `seeder/data-test/staff-logins/` |
| `#9104` | T2 IT (owner) | `staff/StaffManagementIT.java` (`#9104`) | `staff/StaffAdminServiceImpl` (`ownerChange`), `web/ProblemTypes.LAST_OWNER` |
| `#9104` | T4 SPA | `pages/__tests__/admin-staff.integration.test.tsx` (refusal shown) | `features/staff/utils/problem-message.ts` |
| `#9105` | T2 IT (owner) | `staff/StaffManagementIT.java` (`#9105`) | `staff/StaffTokenAuthentication`, `staff/StaffDirectory` |
| `#9105` | T1 unit | `staff/StaffDirectoryTest.java` | `staff/StaffDirectory` (30-second cache) |
| `#9106` | T2 IT (owner) | `staff/StaffManagementIT.java` (`#9106`, including `shouldRefuseAnOperatorEveryChangeToStaffLogins`) | `staff/SupportGrantServiceImpl`, `staff/SupportRequestAudit`, `audit/AuditRecorder`, `config/SecurityConfig` (`notUnderSupport`) |
| `#9106` | T4 SPA | `pages/__tests__/admin-staff.integration.test.tsx` (support access; the operator's read-only staff list) | `features/staff/components/support-panel.tsx`, `features/staff/components/staff-panel.tsx` |
| `#9107` | T2 IT (owner) | `staff/StaffScopeIT.java` (`#9107`) | `account/CompetitorContact.withoutPersonalDetails`, `registration/RegistrationAdminServiceImpl`, `order/OrderAdminServiceImpl.view` |
| `#9107` | T2 IT | `registration/AdminRegistrationIT.shouldListAPageOfSignUpsThatNameNoAccount` (a page with no linked account lists, rather than 500) | `registration/RegistrationAdminServiceImpl.contactOf` |
| `#9131` | T2 IT (owner) | `staff/StaffManagementIT.shouldSignAnAthleteInToTheSameAccountAfterTheMove` | `config/RoutingJwtDecoder`, `config/IssuerAwareAuthoritiesConverter` |
| `#9132` | T2 IT (owner) | `staff/StaffManagementIT.java` (`#9132`), `config/LocalSignInIT.java` | `staff/StaffBootstrap`, `web/LocalSignInController` |
| `#9133` | T1 unit (owner) | `config/IssuerAwareAuthoritiesConverterTest.java` (`#9133`) | `config/IssuerAwareAuthoritiesConverter` |
| `#9133` | T2 IT | `staff/StaffManagementIT.shouldGiveAnAthleteTokenNoStaffRight` | `config/SecurityConfig` |
| `#9120` | T2 IT (owner) | `organisation/PaymentSettingsIT.java` (`#9120`) | `organisation/PaymentSettingsServiceImpl`, `organisation/StripeConnectGatewayImpl`, `organisation/OrganisationAdminController` (`/payments`) |
| `#9120` | T2 IT | `organisation/ConnectEventIT.shouldConnectAPendingAccountWhenStripeReportsChargesEnabled` | `organisation/ConnectEventServiceImpl`, `PaymentSettingsServiceImpl.onAccountUpdated` |
| `#9120` | T4 SPA | `pages/__tests__/admin-payments-page.integration.test.tsx` (`#9120`) | `pages/AdminPaymentsPage.tsx`, `features/organisation/components/{payments-panel,payee-row}.tsx`, `lib/checkout-redirect.ts` (`goToStripeOnboarding`), `features/staff/utils/staff-access.ts` (`payments`) |
| `#9121` | T2 IT (owner) | `registration/ConnectedSignUpIT.java` (`#9121`) | `registration/RegistrationServiceImpl`, `organisation/PaymentAccountsImpl`, `registration/StripeWebhookServiceImpl.applyEvent` |
| `#9121` | T2 IT | `organisation/ConnectEventIT.java` (signature, served event, unknown account, fetch failure, forwarded token, invalid id) | `organisation/ConnectEventServiceImpl`, `ConnectWebhookController`, `InternalStripeEventController`, `config/SecurityConfig`, `config/ReadOnlyModeFilter` |
| `#9121` | T1 unit | `common/PlatformFeeTest.java`, `registration/StripePaymentGatewayTest.java` (`#9121`) | `common/PlatformFee`, `common/PaymentRoute`, `registration/StripePaymentGateway` |
| `#9051` | T2 IT (owner) | `order/ConnectedOrderIT.shouldPayTheOrderIntoTheOrganisationsAccountAndCountItOnceStripeConfirms` | `order/OrderServiceImpl`, `order/OrderWebhookServiceImpl.applyEvent`, `order/OrderAdminServiceImpl.toDto` |
| `#9051` | T1 unit | `order/StripeShopPaymentGatewayTest.java` (`#9051`) | `order/StripeShopPaymentGateway` |
| `#9051` | T2 IT | `order/OrderHoldSweepIT.shouldAskStripeAboutAConnectedCheckoutOnTheAccountThatHoldsIt` | `OrderServiceImpl` hold sweep (`checkoutStatus` on the order's `stripeAccount`) |
| `#9121` | T2 IT | `registration/HoldSweepIT.shouldAskStripeAboutAConnectedCheckoutOnTheAccountThatHoldsIt` | `RegistrationServiceImpl` hold sweep (`checkoutStatus` on the payment's `stripeAccount`) |
| `#9122` | T2 IT (owner) | `registration/ConnectedSignUpIT.java`, `order/ConnectedOrderIT.java` (`#9122`) | `PaymentAccountsImpl.refundRoute`, `registration/CancellationServiceImpl`, `order/OrderAdminServiceImpl`, `OrderServiceImpl.refundLatePayment` |
| `#9122` | T1 unit | `registration/StripePaymentGatewayTest`, `order/StripeShopPaymentGatewayTest` (`#9122`) | both gateways' `refundParams` |
| `#9123` | T2 IT (owner) | `registration/ConnectedSignUpIT`, `order/ConnectedOrderIT`, `organisation/PaymentSettingsIT` (`#9123`) | `PaymentAccountsImpl.routeFor`, `web/ProblemTypes.PAYMENT_ACCOUNT_MISSING`, `PaymentSettingsServiceImpl` (`sellingBlocked`) |
| `#9123` | T4 SPA | `pages/__tests__/admin-payments-page.integration.test.tsx` (`#9123`) | `features/organisation/components/payee-row.tsx` |
| `#9124` | T2 IT (owner) | `staff/StaffScopeIT.shouldShowSalesFiguresByAccountToOwnerAndManagerOnly` | `registration/AdminRegistrationDto`, `order/AdminOrderDto` (`stripeAccount`, `applicationFeeCents`), the slice 5 `MONEY_FIGURES` rules |
| `#9125` | T2 IT (owner) | `organisation/PaymentSettingsIT.shouldSwitchModeOnlyWhenTheOwnerConfirms`, `registration/ConnectedSignUpIT.shouldKeepTakenPaymentsWithTheirAccountAfterTheModeSwitches` | `PaymentSettingsServiceImpl.switchMode` |
| `#9125` | T4 SPA | `pages/__tests__/admin-payments-page.integration.test.tsx` (`#9125`) | `features/organisation/components/payment-mode-switch.tsx` |
