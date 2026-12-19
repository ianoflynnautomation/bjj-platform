import { useMutation } from '@tanstack/react-query'
import { isAxiosError } from 'axios'
import { useState, type JSX } from 'react'
import { Button } from '@/components/ui/button/button'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { uiContent } from '@/config/ui-content'
import { InsightsTestIds } from '@/constants/insightsDataTestIds'
import { downloadCsv } from '@/features/competition-admin/utils/download-csv'
import { useFeatureFlag } from '@/features/feature-flags'
import { useLocations } from '@/features/organisation/hooks/useLocations'
import { problemMessage } from '@/features/organisation/utils/problem-message'
import { useStaff } from '@/features/staff/hooks/useStaff'
import { mayUse } from '@/features/staff/utils/staff-access'
import {
  REVENUE_DIMENSIONS,
  type ReportKind,
  type ReportQuery,
  type ReportRowDto,
  type RevenueDimension,
} from '@/types/insights'
import { exportReport } from '../api/get-reports'
import { useReport } from '../hooks/useReports'
import { lastMonth, rowId, validPeriod } from '../utils/report-format'
import { PeriodControls } from './period-controls'
import { ReportDrilldown } from './report-drilldown'
import { ReportSchedules } from './report-schedules'
import { ReportTable } from './report-table'

const copy = uiContent.insights.reports
const periodCopy = uiContent.insights.period

interface ReportViewProps {
  query: ReportQuery
}

/** One report's table, its drill-down and its export. */
const ReportView = function ReportView({
  query,
}: ReportViewProps): JSX.Element {
  const report = useReport(query)
  const [chosen, setChosen] = useState<ReportRowDto | null>(null)
  const [exportError, setExportError] = useState<string | null>(null)
  const exportCsv = useMutation({
    mutationFn: () => exportReport(query),
    onSuccess: csv => {
      setExportError(null)
      downloadCsv(csv, `${query.report}-${query.from}-${query.to}.csv`)
    },
    onError: failure =>
      setExportError(`${copy.exportFailed} ${problemMessage(failure)}`),
  })
  const notOn =
    report.isError &&
    isAxiosError(report.error) &&
    report.error.response?.status === 404
  return (
    <div className="space-y-6">
      {report.isPending && <LoadingState />}
      {notOn && (
        <p className="rounded-xl bg-surface-solid p-4 text-sm text-fg-muted ring-1 ring-hairline">
          {copy.notOn}
        </p>
      )}
      {report.isError && !notOn && (
        <ErrorState
          message={copy.loadFailed}
          onRetry={() => void report.refetch()}
        />
      )}
      {report.data !== undefined && (
        <>
          <div className="flex flex-wrap items-center justify-end gap-3">
            <Button
              variant="outline"
              size="sm"
              disabled={exportCsv.isPending}
              onClick={() => exportCsv.mutate()}
              data-testid={InsightsTestIds.REPORT_EXPORT}
            >
              {copy.export}
            </Button>
          </div>
          {exportError !== null && (
            <p className="text-sm text-fg-muted" role="alert">
              {exportError}
            </p>
          )}
          <ReportTable
            report={report.data}
            selected={chosen === null ? null : rowId(chosen)}
            onSelect={setChosen}
            dataTestId={InsightsTestIds.REPORT_TABLE}
            rowTestId={InsightsTestIds.REPORT_ROW}
          />
          {chosen !== null && (
            <ReportDrilldown
              query={query}
              row={chosen}
              onClose={() => setChosen(null)}
              dataTestId={InsightsTestIds.REPORT_DRILLDOWN}
              rowTestId={InsightsTestIds.REPORT_DRILLDOWN_ROW}
            />
          )}
        </>
      )}
    </div>
  )
}

/**
 * Revenue, retention and attendance reports for a period and locations, with
 * export and scheduled emails (#9290, #9291). Revenue is offered only with
 * Billing on and to roles that see money; the API refuses it otherwise (#9293).
 */
export const ReportsPanel = function ReportsPanel(): JSX.Element {
  const staff = useStaff()
  const billing = useFeatureFlag('Billing')
  const gym = useFeatureFlag('Gym')
  const attendance = useFeatureFlag('Attendance')
  const locations = useLocations()
  const kinds: ReportKind[] = [
    ...(billing && mayUse(staff, 'moneyFigures') ? (['revenue'] as const) : []),
    ...(gym ? (['retention'] as const) : []),
    ...(attendance ? (['attendance'] as const) : []),
  ]
  const [period, setPeriod] = useState({ ...lastMonth(), locationId: '' })
  const [picked, setPicked] = useState<ReportKind | null>(null)
  const [dimension, setDimension] = useState<RevenueDimension>('location')
  const kind = picked !== null && kinds.includes(picked) ? picked : kinds[0]
  // An owner works everywhere; anyone else picks among the locations they work at.
  const open = (locations.data?.data ?? []).filter(
    location =>
      location.state === 'OPEN' &&
      (staff === null ||
        staff.role === 'OWNER' ||
        staff.locationIds.includes(location.id))
  )
  const valid = validPeriod(period.from, period.to)
  const query: ReportQuery | null =
    kind === undefined || !valid
      ? null
      : {
          report: kind,
          from: period.from,
          to: period.to,
          locationIds: period.locationId === '' ? [] : [period.locationId],
          ...(kind === 'revenue' ? { dimension } : {}),
        }

  return (
    <section className="space-y-8" data-testid={InsightsTestIds.REPORTS}>
      <header className="space-y-2">
        <h1 className="display-expanded text-3xl font-bold text-fg">
          {copy.heading}
        </h1>
        <p className="text-sm text-fg-subtle">{copy.intro}</p>
      </header>
      {kind === undefined ? (
        <p className="rounded-xl bg-surface-solid p-4 text-sm text-fg-muted ring-1 ring-hairline">
          {copy.nothingOn}
        </p>
      ) : (
        <>
          <div className="space-y-4">
            <div
              role="group"
              aria-label={copy.reportLabel}
              className="flex flex-wrap gap-2"
            >
              {kinds.map(each => (
                <Button
                  key={each}
                  variant={each === kind ? 'solid' : 'outline'}
                  size="sm"
                  aria-pressed={each === kind}
                  onClick={() => setPicked(each)}
                >
                  {copy.kinds[each]}
                </Button>
              ))}
            </div>
            <PeriodControls
              idPrefix="report"
              from={period.from}
              to={period.to}
              locationId={period.locationId}
              locations={open}
              onChange={setPeriod}
            />
            {kind === 'revenue' && (
              <label
                className="block max-w-xs text-sm font-medium text-fg"
                htmlFor="report-dimension"
              >
                {copy.dimensionLabel}
                <select
                  id="report-dimension"
                  className="mt-1 block w-full rounded-lg bg-surface-solid px-3 py-2 text-sm text-fg ring-1 ring-hairline focus:outline-none focus-visible:ring-2 focus-visible:ring-ring-focus"
                  value={dimension}
                  onChange={event =>
                    setDimension(event.target.value as RevenueDimension)
                  }
                >
                  {REVENUE_DIMENSIONS.map(each => (
                    <option key={each} value={each}>
                      {copy.dimensions[each]}
                    </option>
                  ))}
                </select>
              </label>
            )}
            {!valid && (
              <p className="text-sm text-fg-muted" role="alert">
                {periodCopy.invalid}
              </p>
            )}
          </div>
          {query !== null && (
            <ReportView key={JSON.stringify(query)} query={query} />
          )}
          {query !== null && staff !== null && (
            <ReportSchedules
              query={query}
              staff={staff}
              dataTestId={InsightsTestIds.SCHEDULES}
              rowTestId={InsightsTestIds.SCHEDULE_ROW}
              formTestId={InsightsTestIds.SCHEDULE_FORM}
            />
          )}
        </>
      )}
    </section>
  )
}
