import type { JSX } from 'react'
import { uiContent } from '@/config/ui-content'
import { cn } from '@/lib/cn'
import type { DashboardFigureDto } from '@/types/insights'
import {
  figureLabel,
  figureValue,
  fill,
  formatAmount,
} from '../utils/dashboard-format'

const copy = uiContent.insights.dashboard

interface FigureCardProps {
  figure: DashboardFigureDto
  selected: boolean
  onSelect: (figure: DashboardFigureDto) => void
  dataTestId?: string
  valueTestId?: string
  className?: string
}

/** One figure. Selecting it lists the records behind it (#9281). */
export const FigureCard = function FigureCard({
  figure,
  selected,
  onSelect,
  dataTestId,
  valueTestId,
  className,
}: FigureCardProps): JSX.Element {
  const label = figureLabel(figure.key)
  const lastMonth =
    figure.previous !== undefined && figure.currency
      ? fill(copy.revenueLastMonth, {
          amount: formatAmount(figure.previous, figure.currency),
        })
      : null
  return (
    <li className={cn('flex', className)} data-testid={dataTestId}>
      <button
        type="button"
        aria-pressed={selected}
        aria-label={fill(copy.showRecords, { figure: label })}
        onClick={() => onSelect(figure)}
        className={cn(
          'flex w-full flex-col gap-1 rounded-xl bg-surface-solid p-4 text-left ring-1 ring-hairline transition-colors hover:ring-border-strong focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-ring-focus',
          selected && 'ring-2 ring-accent'
        )}
      >
        <span className="text-sm font-semibold text-fg-muted">{label}</span>
        <span
          className="text-3xl font-bold text-fg tabular-nums"
          data-testid={valueTestId}
        >
          {figureValue(figure)}
        </span>
        {lastMonth !== null && (
          <span className="text-xs text-fg-subtle">{lastMonth}</span>
        )}
      </button>
    </li>
  )
}
