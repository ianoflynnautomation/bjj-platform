import type { JSX } from 'react'
import { uiContent } from '@/config/ui-content'
import { cn } from '@/lib/cn'
import type { ClassFillDto, ClassFillStatus } from '@/types/insights'
import { fill } from '../utils/dashboard-format'

const copy = uiContent.insights.analytics.classes

const STATUS_STYLE: Record<ClassFillStatus, string> = {
  fills: 'bg-accent text-on-accent',
  under: 'ring-1 ring-border-strong text-fg',
  between: 'bg-muted text-fg-muted',
}

interface ClassFillTableProps {
  classes: ClassFillDto[]
  locationNames: Record<string, string>
  dataTestId?: string
  rowTestId?: string
}

function percent(value: number): string {
  return fill(copy.percent, { value: String(value) })
}

/**
 * Each class's average fill against its places, its trend by week, and
 * whether it fills or runs under the chosen levels (#9301). The status is a
 * word, not only a colour.
 */
export const ClassFillTable = function ClassFillTable({
  classes,
  locationNames,
  dataTestId,
  rowTestId,
}: ClassFillTableProps): JSX.Element {
  if (classes.length === 0) {
    return (
      <p className="text-sm text-fg-subtle" data-testid={dataTestId}>
        {copy.empty}
      </p>
    )
  }
  const several = new Set(classes.map(each => each.locationId)).size > 1
  return (
    <div
      className="overflow-x-auto rounded-xl bg-surface-solid ring-1 ring-hairline"
      data-testid={dataTestId}
    >
      <table className="w-full text-left text-sm">
        <caption className="sr-only">{copy.tableCaption}</caption>
        <thead className="text-xs text-fg-subtle">
          <tr>
            <th scope="col" className="px-4 py-3 font-medium">
              {copy.class}
            </th>
            <th scope="col" className="px-4 py-3 text-right font-medium">
              {copy.sessions}
            </th>
            <th scope="col" className="px-4 py-3 text-right font-medium">
              {copy.checkIns}
            </th>
            <th scope="col" className="px-4 py-3 text-right font-medium">
              {copy.averageFill}
            </th>
            <th scope="col" className="px-4 py-3 font-medium">
              {copy.trend}
            </th>
            <th scope="col" className="px-4 py-3 font-medium">
              {copy.status}
            </th>
          </tr>
        </thead>
        <tbody className="divide-y divide-hairline">
          {classes.map(row => (
            <tr key={row.classId} data-testid={rowTestId}>
              <th scope="row" className="px-4 py-3 font-medium text-fg">
                {row.name ?? copy.unnamed}
                {several ? (
                  <span className="block text-xs font-normal text-fg-subtle">
                    {locationNames[row.locationId] ?? row.locationId}
                  </span>
                ) : null}
              </th>
              <td className="px-4 py-3 text-right tabular-nums">
                {row.sessions}
              </td>
              <td className="px-4 py-3 text-right tabular-nums">
                {row.checkIns}
              </td>
              <td className="px-4 py-3 text-right tabular-nums">
                {row.averageFill === undefined ? (
                  <span className="text-fg-subtle">{copy.noBasis}</span>
                ) : (
                  <>
                    {percent(row.averageFill)}
                    {row.basis === 'usualSize' ? (
                      <span className="block text-xs text-fg-subtle">
                        {copy.usualSize}
                      </span>
                    ) : null}
                  </>
                )}
              </td>
              <td className="px-4 py-3 text-fg-muted tabular-nums">
                {row.trend.map(week => percent(week.fill)).join(' → ')}
              </td>
              <td className="px-4 py-3">
                {row.status === undefined ? null : (
                  <span
                    className={cn(
                      'inline-block rounded-full px-2 py-0.5 text-xs font-medium',
                      STATUS_STYLE[row.status]
                    )}
                  >
                    {copy.statuses[row.status]}
                  </span>
                )}
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
