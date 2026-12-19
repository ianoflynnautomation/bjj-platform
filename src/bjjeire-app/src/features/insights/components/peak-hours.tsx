import type { JSX } from 'react'
import { uiContent } from '@/config/ui-content'
import { cn } from '@/lib/cn'
import type { LocationPeakHoursDto } from '@/types/insights'
import {
  heatmapHours,
  hourLabel,
  shade,
  weekdayName,
} from '../utils/analytics-format'
import { fill } from '../utils/dashboard-format'
import { monthName } from '../utils/report-format'

const copy = uiContent.insights.analytics.peak
const WEEKDAYS = [1, 2, 3, 4, 5, 6, 7]

// Shading steps of the accent hue. Partial shades stay light enough for body text in either theme; only the full
// accent carries the on-accent colour, the pair the token contrast check covers.
const SHADES = [
  'text-fg-subtle',
  'bg-accent/10 text-fg',
  'bg-accent/25 text-fg',
  'bg-accent/40 text-fg',
  'bg-accent text-on-accent',
] as const

interface PeakHoursProps {
  location: LocationPeakHoursDto
  dataTestId?: string
  busiestTestId?: string
}

/**
 * Check-ins by weekday and hour at one location, and by month (#9300). The
 * busiest cell is called out in words as well as by shade, and every cell
 * holds its count, so nothing depends on colour alone.
 */
export const PeakHours = function PeakHours({
  location,
  dataTestId,
  busiestTestId,
}: PeakHoursProps): JSX.Element {
  const counts = new Map(
    location.cells.map(cell => [`${cell.weekday}-${cell.hour}`, cell.value])
  )
  const max = Math.max(0, ...location.cells.map(cell => cell.value))
  const hours = heatmapHours(location.cells.map(cell => cell.hour))
  const name = location.name ?? location.locationId
  const busiest = location.busiest
  return (
    <section className="space-y-4" data-testid={dataTestId}>
      <h3 className="text-base font-semibold text-fg">{name}</h3>
      <p className="text-sm text-fg-muted" data-testid={busiestTestId}>
        {busiest === undefined
          ? copy.noCheckIns
          : fill(copy.busiest, {
              weekday: weekdayName(busiest.weekday, 'long'),
              hour: hourLabel(busiest.hour),
              count: String(busiest.value),
            })}
      </p>
      <div className="overflow-x-auto rounded-xl bg-surface-solid p-3 ring-1 ring-hairline">
        <table className="border-separate border-spacing-0.5 text-center text-xs tabular-nums">
          <caption className="sr-only">
            {fill(copy.tableCaption, { location: name })}
          </caption>
          <thead>
            <tr>
              <td />
              {hours.map(hour => (
                <th
                  key={hour}
                  scope="col"
                  className="px-1 font-normal text-fg-subtle"
                >
                  {String(hour).padStart(2, '0')}
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {WEEKDAYS.map(weekday => (
              <tr key={weekday}>
                <th
                  scope="row"
                  className="pr-2 text-left font-normal text-fg-subtle"
                >
                  {weekdayName(weekday)}
                </th>
                {hours.map(hour => {
                  const value = counts.get(`${weekday}-${hour}`) ?? 0
                  return (
                    <td
                      key={hour}
                      className={cn(
                        'size-7 rounded',
                        SHADES[shade(value, max)]
                      )}
                      title={fill(copy.cell, {
                        weekday: weekdayName(weekday, 'long'),
                        hour: hourLabel(hour),
                        count: String(value),
                      })}
                    >
                      {value > 0 ? value : ''}
                    </td>
                  )
                })}
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <table className="w-full max-w-sm text-left text-sm">
        <caption className="text-left text-sm font-medium text-fg">
          {copy.months}
        </caption>
        <thead className="text-xs text-fg-subtle">
          <tr>
            <th scope="col" className="py-1 font-medium">
              {copy.month}
            </th>
            <th scope="col" className="py-1 text-right font-medium">
              {copy.checkIns}
            </th>
          </tr>
        </thead>
        <tbody className="divide-y divide-hairline">
          {location.months.map(month => (
            <tr key={month.month}>
              <td className="py-1 text-fg-muted">{monthName(month.month)}</td>
              <td className="py-1 text-right text-fg tabular-nums">
                {month.value}
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </section>
  )
}
