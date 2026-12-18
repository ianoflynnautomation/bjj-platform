import type { JSX } from 'react'
import { uiContent } from '@/config/ui-content'
import type { DashboardTrendPointDto } from '@/types/insights'
import { fill, shortDay, weekday } from '../utils/dashboard-format'

const copy = uiContent.insights.dashboard.trend

// One column per day in a box 100 units wide; the bar is the middle 60% of its column.
const PLOT_HEIGHT = 100
const COLUMN = 100 / 7
const BAR = COLUMN * 0.6

interface CheckInTrendProps {
  points: DashboardTrendPointDto[]
  dataTestId?: string
}

/**
 * Check-ins on each of the last seven days, from the daily rollups
 * (ADR-0034). One series in the accent hue, so no legend. Today's bar carries
 * its value; every bar has a tooltip, and the table beside it gives every value
 * to a screen reader.
 */
export const CheckInTrend = function CheckInTrend({
  points,
  dataTestId,
}: CheckInTrendProps): JSX.Element {
  const max = Math.max(1, ...points.map(point => point.value))
  const last = points[points.length - 1]
  return (
    <section className="space-y-3" data-testid={dataTestId}>
      <h2 className="text-lg font-semibold text-fg">{copy.heading}</h2>
      <div className="rounded-xl bg-surface-solid p-4 ring-1 ring-hairline">
        <div className="grid grid-cols-7 text-center text-xs text-fg-muted tabular-nums">
          {points.map(point => (
            <span key={point.day} aria-hidden="true">
              {point === last ? point.value : ' '}
            </span>
          ))}
        </div>
        <svg
          viewBox={`0 0 100 ${PLOT_HEIGHT}`}
          preserveAspectRatio="none"
          className="h-32 w-full"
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
          {points.map((point, index) => {
            const height = (point.value / max) * (PLOT_HEIGHT - 4)
            return (
              <rect
                key={point.day}
                x={index * COLUMN + (COLUMN - BAR) / 2}
                y={PLOT_HEIGHT - height}
                width={BAR}
                height={height}
                rx={1.5}
                className="fill-accent"
              >
                <title>
                  {fill(copy.bar, {
                    day: shortDay(point.day),
                    count: String(point.value),
                  })}
                </title>
              </rect>
            )
          })}
        </svg>
        <div className="mt-2 grid grid-cols-7 text-center text-xs text-fg-subtle">
          {points.map(point => (
            <span key={point.day} aria-hidden="true">
              {weekday(point.day)}
            </span>
          ))}
        </div>
        <table className="sr-only">
          <caption>{copy.tableCaption}</caption>
          <thead>
            <tr>
              <th scope="col">{copy.day}</th>
              <th scope="col">{copy.checkIns}</th>
            </tr>
          </thead>
          <tbody>
            {points.map(point => (
              <tr key={point.day}>
                <td>{shortDay(point.day)}</td>
                <td>{point.value}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </section>
  )
}
