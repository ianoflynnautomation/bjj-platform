import { useState, type JSX } from 'react'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { uiContent } from '@/config/ui-content'
import { InsightsTestIds } from '@/constants/insightsDataTestIds'
import type { DashboardFigureDto, DashboardFigureRef } from '@/types/insights'
import { useDashboard } from '../hooks/useDashboard'
import { figureId } from '../utils/dashboard-format'
import { CheckInTrend } from './check-in-trend'
import { FigureCard } from './figure-card'
import { FigureDrilldown } from './figure-drilldown'
import { SessionsToday } from './sessions-today'

const copy = uiContent.insights.dashboard

/**
 * Where the gym stands today (#9280). Figures come from the API only: a figure
 * whose feature is off is not sent, so it is not shown (#9283), and money
 * figures reach only the roles that may see them (#9282).
 */
export const TodayDashboard = function TodayDashboard(): JSX.Element {
  const dashboard = useDashboard()
  const [chosen, setChosen] = useState<DashboardFigureRef | null>(null)

  function select(figure: DashboardFigureDto): void {
    setChosen(
      figure.currency
        ? { key: figure.key, currency: figure.currency }
        : { key: figure.key }
    )
  }

  const data = dashboard.data
  const chosenId =
    chosen === null
      ? null
      : chosen.currency
        ? `${chosen.key}:${chosen.currency}`
        : chosen.key
  const nothingOn =
    data !== undefined &&
    data.figures.length === 0 &&
    data.sessions === undefined &&
    data.checkInTrend === undefined

  return (
    <section className="space-y-8" data-testid={InsightsTestIds.DASHBOARD}>
      <header className="space-y-2">
        <h1 className="display-expanded text-3xl font-bold text-fg">
          {copy.heading}
        </h1>
        <p className="text-sm text-fg-subtle">{copy.intro}</p>
      </header>
      {dashboard.isPending && <LoadingState />}
      {dashboard.isError && (
        <ErrorState
          message={copy.loadFailed}
          onRetry={() => void dashboard.refetch()}
        />
      )}
      {nothingOn && (
        <p
          className="rounded-xl bg-surface-solid p-4 text-sm text-fg-muted ring-1 ring-hairline"
          data-testid={InsightsTestIds.NOTHING_ON}
        >
          {copy.nothingOn}
        </p>
      )}
      {data !== undefined && data.figures.length > 0 && (
        <ul
          aria-label={copy.figuresLabel}
          className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4"
        >
          {data.figures.map(figure => (
            <FigureCard
              key={figureId(figure)}
              figure={figure}
              selected={chosenId === figureId(figure)}
              onSelect={select}
              dataTestId={InsightsTestIds.FIGURE}
              valueTestId={InsightsTestIds.FIGURE_VALUE}
            />
          ))}
        </ul>
      )}
      {chosen !== null && (
        <FigureDrilldown
          figure={chosen}
          onClose={() => setChosen(null)}
          dataTestId={InsightsTestIds.DRILLDOWN}
          rowTestId={InsightsTestIds.DRILLDOWN_ROW}
        />
      )}
      {data?.sessions !== undefined && (
        <SessionsToday
          sessions={data.sessions}
          dataTestId={InsightsTestIds.SESSIONS}
          rowTestId={InsightsTestIds.SESSION_ROW}
        />
      )}
      {data?.checkInTrend !== undefined && (
        <CheckInTrend
          points={data.checkInTrend}
          dataTestId={InsightsTestIds.TREND}
        />
      )}
    </section>
  )
}
