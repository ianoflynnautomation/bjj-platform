import type { JSX } from 'react'
import { uiContent } from '@/config/ui-content'
import type { ForecastMonthDto } from '@/types/insights'
import { fill, formatAmount } from '../utils/dashboard-format'
import { monthName } from '../utils/report-format'

const copy = uiContent.insights.forecast

interface ForecastTableProps {
  caption: string
  currency: string
  months: ForecastMonthDto[]
  whatIf?: ForecastMonthDto[]
  rowTestId?: string
}

/** Each month's expected revenue and range, and with changes tried, the changed figure beside it. */
export const ForecastTable = function ForecastTable({
  caption,
  currency,
  months,
  whatIf,
  rowTestId,
}: ForecastTableProps): JSX.Element {
  const cell = 'px-3 py-2 text-left'
  return (
    <div className="overflow-x-auto rounded-xl bg-surface-solid ring-1 ring-hairline">
      <table className="w-full text-sm text-fg">
        <caption className="sr-only">{caption}</caption>
        <thead className="text-xs text-fg-subtle">
          <tr>
            <th scope="col" className={cell}>
              {copy.month}
            </th>
            <th scope="col" className={`${cell} text-right`}>
              {copy.expected}
            </th>
            <th scope="col" className={`${cell} text-right`}>
              {copy.range}
            </th>
            {whatIf && (
              <th scope="col" className={`${cell} text-right`}>
                {copy.whatIf}
              </th>
            )}
          </tr>
        </thead>
        <tbody>
          {months.map((month, index) => (
            <tr
              key={month.month}
              className="border-t border-hairline"
              data-testid={rowTestId}
            >
              <th scope="row" className={`${cell} font-medium`}>
                {monthName(month.month)}
                {month.nextYear && (
                  <>
                    <span className="sr-only">, </span>
                    <span className="ml-2 rounded-md bg-muted px-1.5 py-0.5 text-xs text-fg-muted">
                      {copy.nextYear}
                    </span>
                  </>
                )}
              </th>
              <td className={`${cell} text-right tabular-nums`}>
                {formatAmount(month.expected, currency)}
              </td>
              <td className={`${cell} text-right tabular-nums text-fg-muted`}>
                {fill(copy.rangeValue, {
                  low: formatAmount(month.low, currency),
                  high: formatAmount(month.high, currency),
                })}
              </td>
              {whatIf && (
                <td className={`${cell} text-right tabular-nums`}>
                  {formatAmount(whatIf[index]?.expected ?? 0, currency)}
                </td>
              )}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
