import type { JSX } from 'react'
import { Button } from '@/components/ui/button/button'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { uiContent } from '@/config/ui-content'
import type { DashboardFigureRef, DashboardRowDto } from '@/types/insights'
import { useDashboardFigure } from '../hooks/useDashboard'
import {
  figureLabel,
  fill,
  formatAmount,
  sessionTime,
  shortDateTime,
  shortDay,
} from '../utils/dashboard-format'

const copy = uiContent.insights.dashboard.drilldown

interface FigureDrilldownProps {
  figure: DashboardFigureRef
  onClose: () => void
  dataTestId?: string
  rowTestId?: string
}

/** What a row shows beside its name: when, or how much. */
function detail(row: DashboardRowDto): string {
  if (row.amount !== undefined && row.currency) {
    return formatAmount(row.amount, row.currency)
  }
  if (row.startsAt) {
    return sessionTime(row.startsAt, row.endsAt)
  }
  if (row.at) {
    return shortDateTime(row.at)
  }
  if (row.on) {
    return shortDay(row.on)
  }
  return ''
}

/**
 * The records behind one figure, read with the figure's own rule, so the count
 * here is the figure (#9281, FR-081).
 */
export const FigureDrilldown = function FigureDrilldown({
  figure,
  onClose,
  dataTestId,
  rowTestId,
}: FigureDrilldownProps): JSX.Element {
  const records = useDashboardFigure(figure)
  const heading = figureLabel(figure.key)
  const data = records.data
  return (
    <section
      className="space-y-4 rounded-xl bg-surface-solid p-4 ring-1 ring-hairline"
      aria-labelledby="insights-drilldown-heading"
      data-testid={dataTestId}
    >
      <div className="flex flex-wrap items-baseline justify-between gap-3">
        <h2
          id="insights-drilldown-heading"
          className="text-lg font-semibold text-fg"
        >
          {fill(copy.heading, { figure: heading })}
        </h2>
        <Button variant="outline" size="sm" onClick={onClose}>
          {copy.close}
        </Button>
      </div>
      {records.isPending && <LoadingState />}
      {records.isError && (
        <ErrorState
          message={copy.loadFailed}
          onRetry={() => void records.refetch()}
        />
      )}
      {data !== undefined && (
        <>
          <p className="text-sm text-fg-muted" role="status">
            {fill(copy.count, { count: String(data.count) })}
            {data.total !== undefined && data.currency
              ? ` · ${fill(copy.total, { amount: formatAmount(data.total, data.currency) })}`
              : null}
          </p>
          {data.rows.length === 0 ? (
            <p className="text-sm text-fg-subtle">{copy.empty}</p>
          ) : (
            <ul className="divide-y divide-hairline">
              {data.rows.map(row => (
                <li
                  key={row.id}
                  className="flex justify-between gap-4 py-2 text-sm"
                  data-testid={rowTestId}
                >
                  <span className="text-fg">{row.label ?? copy.unnamed}</span>
                  <span className="text-fg-muted tabular-nums">
                    {detail(row)}
                  </span>
                </li>
              ))}
            </ul>
          )}
        </>
      )}
    </section>
  )
}
