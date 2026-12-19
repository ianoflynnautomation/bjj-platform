import type { JSX } from 'react'
import { uiContent } from '@/config/ui-content'
import type { ReportDto, ReportRowDto } from '@/types/insights'
import { fill, shortDay } from '../utils/dashboard-format'
import { rowId, rowPart, rowValue } from '../utils/report-format'

const copy = uiContent.insights.reports

interface ReportTableProps {
  report: ReportDto
  selected: string | null
  onSelect: (row: ReportRowDto) => void
  dataTestId?: string
  rowTestId?: string
}

/** A row's extra line: what a rate or an average is made of. */
function detail(row: ReportRowDto): string | null {
  if (row.metric === 'churnRate' && row.base !== undefined) {
    return fill(copy.churnDetail, {
      count: String(row.count),
      base: String(row.base),
    })
  }
  return null
}

/**
 * One report as a table (#9290). Each row's records button opens the list
 * read by the row's own rule, so its count is the row's (FR-081).
 */
export const ReportTable = function ReportTable({
  report,
  selected,
  onSelect,
  dataTestId,
  rowTestId,
}: ReportTableProps): JSX.Element {
  const caption = fill(copy.tableCaption, {
    report: copy.kinds[report.report],
    from: shortDay(report.from),
    to: shortDay(report.to),
  })
  return (
    <div
      className="overflow-x-auto rounded-xl bg-surface-solid ring-1 ring-hairline"
      data-testid={dataTestId}
    >
      <table className="w-full text-left text-sm">
        <caption className="sr-only">{caption}</caption>
        <thead className="text-xs text-fg-subtle">
          <tr>
            <th scope="col" className="px-4 py-3 font-medium">
              {copy.figure}
            </th>
            <th scope="col" className="px-4 py-3 font-medium">
              {copy.part}
            </th>
            <th scope="col" className="px-4 py-3 text-right font-medium">
              {copy.value}
            </th>
            <th scope="col" className="px-4 py-3 text-right font-medium">
              {copy.records}
            </th>
          </tr>
        </thead>
        <tbody className="divide-y divide-hairline">
          {report.rows.map(row => {
            const metric = copy.metrics[row.metric]
            const part = rowPart(row)
            const extra = detail(row)
            const id = rowId(row)
            return (
              <tr
                key={id}
                data-testid={rowTestId}
                className={selected === id ? 'bg-muted' : undefined}
              >
                <th scope="row" className="px-4 py-3 font-medium text-fg">
                  {metric}
                </th>
                <td className="px-4 py-3 text-fg-muted">{part}</td>
                <td className="px-4 py-3 text-right text-fg tabular-nums">
                  {rowValue(row)}
                  {extra === null ? null : (
                    <span className="block text-xs text-fg-subtle">
                      {extra}
                    </span>
                  )}
                </td>
                <td className="px-4 py-3 text-right">
                  <button
                    type="button"
                    className="rounded text-accent tabular-nums underline-offset-2 hover:underline focus:outline-none focus-visible:ring-2 focus-visible:ring-ring-focus"
                    aria-pressed={selected === id}
                    aria-label={fill(copy.showRecords, {
                      figure: `${metric}, ${part}`,
                    })}
                    onClick={() => onSelect(row)}
                  >
                    {row.count}
                  </button>
                </td>
              </tr>
            )
          })}
        </tbody>
      </table>
    </div>
  )
}
