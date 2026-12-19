import { isAxiosError } from 'axios'
import { useState, type JSX } from 'react'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { uiContent } from '@/config/ui-content'
import { InsightsTestIds } from '@/constants/insightsDataTestIds'
import { useLocations } from '@/features/organisation/hooks/useLocations'
import { useStaff } from '@/features/staff/hooks/useStaff'
import type { AnalyticsQuery } from '@/types/insights'
import { useClassFill, usePeakHours } from '../hooks/useReports'
import { lastMonth, validPeriod } from '../utils/report-format'
import { ClassFillTable } from './class-fill'
import { PeakHours } from './peak-hours'
import { PeriodControls } from './period-controls'

const copy = uiContent.insights.analytics
const periodCopy = uiContent.insights.period

const DEFAULT_BELOW = 25
const DEFAULT_FILLS = 80

interface AnalyticsViewProps {
  query: AnalyticsQuery
  locationNames: Record<string, string>
}

function notOn(error: unknown): boolean {
  return isAxiosError(error) && error.response?.status === 404
}

const AnalyticsView = function AnalyticsView({
  query,
  locationNames,
}: AnalyticsViewProps): JSX.Element {
  const [below, setBelow] = useState(DEFAULT_BELOW)
  const [fills, setFills] = useState(DEFAULT_FILLS)
  const levelsValid = below >= 1 && fills <= 100 && below < fills
  const peak = usePeakHours(query)
  const classes = useClassFill(
    query,
    levelsValid ? below : DEFAULT_BELOW,
    levelsValid ? fills : DEFAULT_FILLS
  )
  const field =
    'mt-1 block w-24 rounded-lg bg-surface-solid px-3 py-2 text-sm text-fg ring-1 ring-hairline focus:outline-none focus-visible:ring-2 focus-visible:ring-ring-focus'
  if (notOn(peak.error) || notOn(classes.error)) {
    return (
      <p className="rounded-xl bg-surface-solid p-4 text-sm text-fg-muted ring-1 ring-hairline">
        {copy.notOn}
      </p>
    )
  }
  return (
    <div className="space-y-10">
      <section className="space-y-6">
        <h2 className="text-lg font-semibold text-fg">{copy.peak.heading}</h2>
        {peak.isPending && <LoadingState />}
        {peak.isError && (
          <ErrorState
            message={copy.loadFailed}
            onRetry={() => void peak.refetch()}
          />
        )}
        {peak.data?.locations.map(location => (
          <PeakHours
            key={location.locationId}
            location={location}
            dataTestId={InsightsTestIds.PEAK_HOURS}
            busiestTestId={InsightsTestIds.PEAK_BUSIEST}
          />
        ))}
      </section>
      <section className="space-y-4">
        <h2 className="text-lg font-semibold text-fg">
          {copy.classes.heading}
        </h2>
        <div className="flex flex-wrap gap-4">
          <label className="text-sm font-medium text-fg" htmlFor="fill-below">
            {copy.classes.below}
            <input
              id="fill-below"
              type="number"
              min={1}
              max={99}
              className={field}
              value={below}
              onChange={event => setBelow(Number(event.target.value))}
            />
          </label>
          <label className="text-sm font-medium text-fg" htmlFor="fill-fills">
            {copy.classes.fills}
            <input
              id="fill-fills"
              type="number"
              min={2}
              max={100}
              className={field}
              value={fills}
              onChange={event => setFills(Number(event.target.value))}
            />
          </label>
        </div>
        {!levelsValid && (
          <p className="text-sm text-fg-muted" role="alert">
            {copy.classes.levelsInvalid}
          </p>
        )}
        {classes.isPending && <LoadingState />}
        {classes.isError && (
          <ErrorState
            message={copy.loadFailed}
            onRetry={() => void classes.refetch()}
          />
        )}
        {classes.data !== undefined && (
          <ClassFillTable
            classes={classes.data.classes}
            locationNames={locationNames}
            dataTestId={InsightsTestIds.CLASS_FILL}
            rowTestId={InsightsTestIds.CLASS_FILL_ROW}
          />
        )}
      </section>
    </div>
  )
}

/** When members come and which classes fill, for a period and locations (#9300, #9301). */
export const AttendanceAnalyticsPanel =
  function AttendanceAnalyticsPanel(): JSX.Element {
    const staff = useStaff()
    const locations = useLocations()
    const [period, setPeriod] = useState({ ...lastMonth(), locationId: '' })
    // An owner works everywhere; anyone else picks among the locations they work at.
    const open = (locations.data?.data ?? []).filter(
      location =>
        location.state === 'OPEN' &&
        (staff === null ||
          staff.role === 'OWNER' ||
          staff.locationIds.includes(location.id))
    )
    const locationNames = Object.fromEntries(
      (locations.data?.data ?? []).map(location => [location.id, location.name])
    )
    const valid = validPeriod(period.from, period.to)
    const query: AnalyticsQuery = {
      from: period.from,
      to: period.to,
      locationIds: period.locationId === '' ? [] : [period.locationId],
    }
    return (
      <section className="space-y-8" data-testid={InsightsTestIds.ANALYTICS}>
        <header className="space-y-2">
          <h1 className="display-expanded text-3xl font-bold text-fg">
            {copy.heading}
          </h1>
          <p className="text-sm text-fg-subtle">{copy.intro}</p>
        </header>
        <PeriodControls
          idPrefix="analytics"
          from={period.from}
          to={period.to}
          locationId={period.locationId}
          locations={open}
          onChange={setPeriod}
        />
        {valid ? (
          <AnalyticsView
            key={JSON.stringify(query)}
            query={query}
            locationNames={locationNames}
          />
        ) : (
          <p className="text-sm text-fg-muted" role="alert">
            {periodCopy.invalid}
          </p>
        )}
      </section>
    )
  }
