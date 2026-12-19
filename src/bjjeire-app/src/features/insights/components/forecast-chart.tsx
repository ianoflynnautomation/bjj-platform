import type { JSX } from 'react'
import { uiContent } from '@/config/ui-content'
import type { ForecastMonthDto } from '@/types/insights'
import { fill, formatAmount } from '../utils/dashboard-format'
import { shortMonth } from '../utils/forecast-format'
import { monthName } from '../utils/report-format'

const copy = uiContent.insights.forecast

// A box 100 units wide and tall; the top 8 units stay clear of the highest point.
const PLOT_HEIGHT = 100
const HEADROOM = 8

interface ForecastChartProps {
  currency: string
  months: ForecastMonthDto[]
  whatIf?: ForecastMonthDto[]
}

function points(
  values: number[],
  max: number,
  column: number
): { x: number; y: number }[] {
  return values.map((value, index) => ({
    x: index * column + column / 2,
    y: PLOT_HEIGHT - (value / max) * (PLOT_HEIGHT - HEADROOM),
  }))
}

function path(line: { x: number; y: number }[]): string {
  return line.map(point => `${point.x},${point.y}`).join(' ')
}

/**
 * Expected revenue each month as a line in the accent hue over its range, a
 * band from the 10th to the 90th percentile. Changes tried are a dashed line
 * in a muted hue, so the two differ by dash as well as colour. The SVG is
 * hidden from screen readers: the table beside it holds every value.
 */
export const ForecastChart = function ForecastChart({
  currency,
  months,
  whatIf,
}: ForecastChartProps): JSX.Element {
  const max = Math.max(
    1,
    ...months.map(month => month.high),
    ...(whatIf ?? []).map(month => month.expected)
  )
  const column = 100 / Math.max(1, months.length)
  const high = points(
    months.map(month => month.high),
    max,
    column
  )
  const low = points(
    months.map(month => month.low),
    max,
    column
  )
  const expected = points(
    months.map(month => month.expected),
    max,
    column
  )
  const changed = whatIf
    ? points(
        whatIf.map(month => month.expected),
        max,
        column
      )
    : null
  return (
    <figure className="space-y-2 rounded-xl bg-surface-solid p-4 ring-1 ring-hairline">
      <figcaption className="sr-only">
        {fill(copy.chartLabel, { currency })}
      </figcaption>
      <svg
        viewBox={`0 0 100 ${PLOT_HEIGHT}`}
        preserveAspectRatio="none"
        className="h-48 w-full"
        aria-hidden="true"
        focusable="false"
      >
        <line
          x1={0}
          x2={100}
          y1={PLOT_HEIGHT}
          y2={PLOT_HEIGHT}
          className="stroke-hairline"
          vectorEffect="non-scaling-stroke"
          strokeWidth={1}
        />
        <polygon
          points={path([...high, ...[...low].reverse()])}
          className="fill-accent-subtle"
        />
        <polyline
          points={path(expected)}
          className="fill-none stroke-accent"
          vectorEffect="non-scaling-stroke"
          strokeWidth={2}
        />
        {changed && (
          <polyline
            points={path(changed)}
            className="fill-none stroke-fg-muted"
            vectorEffect="non-scaling-stroke"
            strokeWidth={2}
            strokeDasharray="6 4"
          />
        )}
        {/* A zero-length line with round caps draws a dot the stretched viewBox cannot squash. */}
        {expected.map((point, index) => (
          <line
            key={months[index]?.month}
            x1={point.x}
            x2={point.x}
            y1={point.y}
            y2={point.y}
            className="stroke-accent"
            vectorEffect="non-scaling-stroke"
            strokeWidth={6}
            strokeLinecap="round"
          >
            <title>
              {`${monthName(months[index]?.month ?? '')}: ${formatAmount(months[index]?.expected ?? 0, currency)}`}
            </title>
          </line>
        ))}
      </svg>
      <div
        className="flex text-center text-xs text-fg-subtle"
        aria-hidden="true"
      >
        {/* On a phone, more than six months show every other label so they do not run together. */}
        {months.map((month, index) => (
          <span
            key={month.month}
            className={
              months.length > 6 && index % 2 === 1
                ? 'invisible min-w-0 flex-1 sm:visible'
                : 'min-w-0 flex-1'
            }
          >
            {shortMonth(month.month)}
          </span>
        ))}
      </div>
      <ul className="flex flex-wrap gap-4 text-xs text-fg-muted">
        <li className="flex items-center gap-2">
          <span className="h-0.5 w-4 bg-accent" aria-hidden="true" />
          {copy.legendExpected}
        </li>
        <li className="flex items-center gap-2">
          <span
            className="h-3 w-4 rounded-sm bg-accent-subtle"
            aria-hidden="true"
          />
          {copy.legendRange}
        </li>
        {changed && (
          <li className="flex items-center gap-2">
            <span
              className="h-0.5 w-4 border-t-2 border-dashed border-fg-muted"
              aria-hidden="true"
            />
            {copy.legendWhatIf}
          </li>
        )}
      </ul>
    </figure>
  )
}
