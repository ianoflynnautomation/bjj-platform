# Traceability: insights

Requirement issues are defined in [spec.md](spec.md). Narrative SSOT for the dashboard (slice S5), reports and attendance analytics (slice S10), and the revenue forecast (slice S11):
[specs/features/insights.md](../../features/insights.md). Later slices stay in
[specs/010-gym-management-insights/spec.md](../../010-gym-management-insights/spec.md).
A row's test path stays "—" until that slice writes the failing test.
Agents `#9330`–`#9333` are traced in the [gym overlay](../gym/traceability.md).

| Issue | Layer | Test path | Implementation path |
| --- | --- | --- | --- |
| `#9280` | T2 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/dashboard/DashboardIT.java` (`shouldShowTodaysClassesMembersNewMembersAndTrialsAndMoneyOnlyWithBilling`, `shouldReadEachLocationOnItsOwnDayAndNeverAddCurrenciesTogether`); SC-005 `dashboard/DashboardPerformanceIT.java` (tag `performance`) | `src/bjjeire-api/src/main/java/com/bjjeire/api/dashboard/`, `src/bjjeire-api/src/main/java/com/bjjeire/api/metrics/` |
| `#9280` | T1 (rules) | `src/bjjeire-api/src/test/java/com/bjjeire/api/metrics/MetricDefinitionsTest.java` | `metrics/Metric.java`, `metrics/MetricDefinitions.java` |
| `#9280` | T4 (page) | `src/bjjeire-app/src/pages/__tests__/admin-dashboard.integration.test.tsx` | `src/bjjeire-app/src/features/insights/`, `pages/AdminDashboardPage.tsx` |
| `#9280` | T6 | `bjjeire-tests/specs/features/insights.md` (planned) | running images |
| `#9281` | T2 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/dashboard/DashboardIT.java` (`shouldLeadEveryFigureToTheRecordsBehindItWithMatchingCounts`, `shouldKeepTheDailyCheckInRollupInStepWithTheRecordsAndRebuildIt`) | `src/bjjeire-api/src/main/java/com/bjjeire/api/dashboard/`, `src/bjjeire-api/src/main/java/com/bjjeire/api/metrics/` |
| `#9281` | T4 (page) | `src/bjjeire-app/src/pages/__tests__/admin-dashboard.integration.test.tsx` | `features/insights/components/figure-drilldown.tsx` |
| `#9281` | T6 | `bjjeire-tests/specs/features/insights.md` (planned) | running images |
| `#9282` | T2 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/dashboard/DashboardIT.java` (`shouldShowAManagerOnlyTheirLocationsAndNoMoneyToCoachesOrFrontDesk`) | `dashboard/GymDashboardServiceImpl.java`, `config/SecurityConfig.java` (`dashboardRules`), `common/StaffPermission.java` (`DASHBOARD_VIEW`) |
| `#9282` | T4 (tab) | `src/bjjeire-app/src/pages/__tests__/admin-dashboard.integration.test.tsx` | `features/admin/components/admin-tabs.tsx`, `features/staff/utils/staff-access.ts` |
| `#9282` | T6 | `bjjeire-tests/specs/features/insights.md` (planned) | running images |
| `#9283` | T2 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/dashboard/DashboardIT.java` (`shouldLeaveOutTheFiguresOfFeaturesThatAreOff`) | `dashboard/GymDashboardServiceImpl.java`, `metrics/MetricsImpl.java` |
| `#9283` | T4 (page) | `src/bjjeire-app/src/pages/__tests__/admin-dashboard.integration.test.tsx` | `features/insights/components/today-dashboard.tsx` |
| `#9283` | T6 | `bjjeire-tests/specs/features/insights.md` (planned) | running images |
| `#9290` | T2 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/report/ReportIT.java` (`shouldShowRevenueByPlanLocationItemAndMethodForThePeriod`, `shouldShowRetentionAndAttendanceForThePeriodAndLocations`, `shouldLeadEveryReportRowToTheRecordsBehindItWithMatchingCounts`, `shouldCountAMembershipCancelledThroughTheApiButNotACancelledTrial`, `shouldDateCancellationsMadeBeforeTheCancelDateWasStored`, `shouldCountRevenueWithNoPaymentMethodAsOther`, `shouldCountAHandPaymentWithNoMembershipAsThePlanNone`) | `src/bjjeire-api/src/main/java/com/bjjeire/api/report/`, `metrics/MetricsImpl.java`, `metrics/MetricDefinitions.java`, `membership/MembershipServiceImpl.java` (`cancelledOn`), `membership/CancelledOnBackfill.java` |
| `#9290` | T1 (rules) | `src/bjjeire-api/src/test/java/com/bjjeire/api/metrics/MetricMathsTest.java` (`shouldSplitAPaymentAcrossItsLinesSoThePartsAddUpExactly`, `shouldNameADeskSaleItemWithoutItsQuantity`, `shouldWorkOutChurnInBasisPointsAndHowLongMembersStay`) | `metrics/MetricMaths.java` |
| `#9290` | T4 (page) | `src/bjjeire-app/src/pages/__tests__/admin-reports.integration.test.tsx` | `src/bjjeire-app/src/features/insights/components/reports-panel.tsx`, `report-table.tsx`, `report-drilldown.tsx`, `pages/AdminReportsPage.tsx` |
| `#9290` | T6 | `bjjeire-tests/specs/features/insights.md` (planned) | running images |
| `#9291` | T2 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/report/ReportIT.java` (`shouldExportTheReportAsUtf8CsvHoldingOnlyTheCallersScope`, `shouldMailASchedulePerRecipientScopeOncePerPeriod`, `shouldStillSendTheOtherSchedulesWhenOneFails`) | `report/ReportCsv.java`, `report/ReportServiceImpl.java` (`sendDue`), `report/ReportScheduleSweep.java`, `common/MailAttachment.java`, `common/SmtpMailer.java` |
| `#9291` | T4 (page) | `src/bjjeire-app/src/pages/__tests__/admin-reports.integration.test.tsx` | `features/insights/components/reports-panel.tsx` (export), `report-schedules.tsx` |
| `#9291` | T6 | `bjjeire-tests/specs/features/insights.md` (planned, the export) | running images |
| `#9292` | T1 (owner) | — (slice S13) | — (slice S13) |
| `#9292` | T6 | `bjjeire-tests/specs/features/insights.md` (planned) | running images |
| `#9293` | T2 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/report/ReportIT.java` (`shouldGiveCoachesAndFrontDeskNoReportsAndManagersOnlyTheirLocations`, `shouldLetAManagerScheduleAReportOnlyToThemselves`) | `config/SecurityConfig.java` (`reportRules`), `common/StaffPermission.java` (`REPORT_VIEW`), `report/ReportScope.java` |
| `#9293` | T4 (tab) | `src/bjjeire-app/src/pages/__tests__/admin-reports.integration.test.tsx` | `features/admin/components/admin-tabs.tsx`, `features/staff/utils/staff-access.ts` (`reports`), `features/insights/components/report-schedules.tsx` |
| `#9293` | T6 | `bjjeire-tests/specs/features/insights.md` (planned) | running images |
| `#9300` | T2 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/attendanceanalytics/AttendanceAnalyticsIT.java` (`shouldShowAttendanceByHourAndWeekdayForEachLocationAndHowItChanges`, `shouldCompactDailyRollupsOlderThanNinetyDaysIntoMonthlyOnesKeepingHourAndWeekday`, `shouldBuildPeakHoursFromCheckInsRecordedBeforeTheRollupsExisted`, `shouldCountALateCheckInOnACompactedDayOnce`, `shouldAddACheckInRecordedThroughTheApiToItsHourCell`) | `src/bjjeire-api/src/main/java/com/bjjeire/api/attendanceanalytics/`, `metrics/MetricsImpl.java` (`hourCells`, `compact`, `backfillHours`), `metrics/MetricListeners.java`, `metrics/MetricRollupSweep.java` |
| `#9300` | T4 (page) | `src/bjjeire-app/src/pages/__tests__/admin-attendance-analytics.integration.test.tsx` | `features/insights/components/attendance-analytics-panel.tsx`, `peak-hours.tsx`, `pages/AdminAttendanceAnalyticsPage.tsx` |
| `#9300` | T6 | `bjjeire-tests/specs/features/insights.md` (planned) | running images |
| `#9301` | T2 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/attendanceanalytics/AttendanceAnalyticsIT.java` (`shouldShowEachClassesAverageFillItsTrendAndWhichFillOrRunUnder`) | `attendanceanalytics/AttendanceAnalyticsServiceImpl.java`, `timetable/TimetableClass.java` (`usualSize`) |
| `#9301` | T1 (rules) | `src/bjjeire-api/src/test/java/com/bjjeire/api/metrics/MetricMathsTest.java` (`shouldMeasureFillAgainstPlacesAndJudgeItAgainstTheChosenLevels`) | `metrics/MetricMaths.java` |
| `#9301` | T4 (page) | `src/bjjeire-app/src/pages/__tests__/admin-attendance-analytics.integration.test.tsx` | `features/insights/components/class-fill.tsx` |
| `#9301` | T6 | `bjjeire-tests/specs/features/insights.md` (planned) | running images |
| `#9302` | T2 (owner) | — (slice S13) | — (slice S13) |
| `#9310` | T2 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/forecast/ForecastIT.java` (`shouldForecastEachMonthToTheFinancialYearEndWithARangeAndWhatItIsBasedOn`, `shouldShowALocationOpenedThisMonthSeparatelyWithNoHistory`, `shouldRunToTheOwnersFinancialYearEndAndShowTheNextYearMarkedInItsLastMonth`, `shouldGiveTheForecastOnlyToOwnersAndManagersForTheirLocationsWhileItIsOn`) | `src/bjjeire-api/src/main/java/com/bjjeire/api/forecast/`, `organisation/FinancialYearEnd.java`, `organisation/OrganisationServiceImpl.java` (`updateFinancialYearEnd`), `config/SecurityConfig.java` (`forecastRules`) |
| `#9310` | T1 (rules) | `src/bjjeire-api/src/test/java/com/bjjeire/api/forecast/ForecastMathsTest.java` (`shouldProjectScheduledChargesWeightedBySurvivalPlusJoinersAndPacks`, `shouldEstimateCancellationRatesByPlanAndTenureBandFallingBackWhenThinlyObserved`, `shouldHoldTheNextThreeMonthsActualsInTheRangeAtLeastEightyPercentOfTheTimeAfterAYearOfBilling` (SC-006), `shouldGiveTheSameForecastForTheSameInputs`, `shouldWeightJoinersBySeasonOnceTwoYearsOfHistoryExist`) | `forecast/ForecastMaths.java` |
| `#9310` | T4 (page) | `src/bjjeire-app/src/pages/__tests__/admin-forecast.integration.test.tsx` | `src/bjjeire-app/src/features/insights/components/forecast-panel.tsx`, `forecast-view.tsx`, `forecast-basis.tsx`, `forecast-chart.tsx`, `forecast-table.tsx`, `forecast-year-end.tsx`, `pages/AdminForecastPage.tsx`, `features/admin/components/admin-tabs.tsx` |
| `#9310` | T6 | `bjjeire-tests/specs/features/insights.md` (planned) | running images |
| `#9311` | T2 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/forecast/ForecastIT.java` (`shouldFlagAShortHistoryAndForecastFromScheduledRenewalsOnly`) | `forecast/ForecastServiceImpl.java` |
| `#9311` | T1 (rules) | `src/bjjeire-api/src/test/java/com/bjjeire/api/forecast/ForecastMathsTest.java` (`shouldProjectScheduledRenewalsOnlyWithAShortHistory`) | `forecast/ForecastMaths.java` |
| `#9311` | T4 (page) | `src/bjjeire-app/src/pages/__tests__/admin-forecast.integration.test.tsx` | `features/insights/components/forecast-view.tsx` |
| `#9311` | T6 | `bjjeire-tests/specs/features/insights.md` (planned) | running images |
| `#9312` | T2 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/forecast/ForecastIT.java` (`shouldShowWhatIfsBesideTheBaseWithoutChangingBilling`) | `forecast/ForecastAdminController.java` (`POST`), `forecast/ForecastWhatIfCommand.java` |
| `#9312` | T1 (rules) | `src/bjjeire-api/src/test/java/com/bjjeire/api/forecast/ForecastMathsTest.java` (`shouldShowEachWhatIfAgainstTheSameBase`) | `forecast/ForecastMaths.java` |
| `#9312` | T4 (page) | `src/bjjeire-app/src/pages/__tests__/admin-forecast.integration.test.tsx` | `features/insights/components/forecast-what-if.tsx`, `forecast-view.tsx` |
| `#9313` | T2 (owner) | — (slice S13) | — (slice S13) |
| `#9320` | T1 (owner) | — (slice S12) | — (slice S12) |
| `#9320` | T6 | `bjjeire-tests/specs/features/insights.md` (planned) | running images |
| `#9321` | T2 (owner) | — (slice S12) | — (slice S12) |
| `#9321` | T6 | `bjjeire-tests/specs/features/insights.md` (planned) | running images |
| `#9322` | T1 (owner) | — (slice S12) | — (slice S12) |
| `#9323` | T2 (owner) | — (slice S12) | — (slice S12) |
| `#9324` | T2 (owner) | — (slice S12) | — (slice S12) |
| `#9324` | T6 | `bjjeire-tests/specs/features/insights.md` (planned) | running images |
