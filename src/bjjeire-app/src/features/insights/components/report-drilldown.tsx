import type { JSX } from 'react'
import { Button } from '@/components/ui/button/button'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { uiContent } from '@/config/ui-content'
import type {
  ReportQuery,
  ReportRecordDto,
  ReportRowDto,
} from '@/types/insights'
import { useReportDrilldown } from '../hooks/useReports'
import {
  fill,
  formatAmount,
  shortDateTime,
  shortDay,
} from '../utils/dashboard-format'
import { rowPart } from '../utils/report-format'

const copy = uiContent.insights.reports

interface ReportDrilldownProps {
  query: ReportQuery
  row: ReportRowDto
  onClose: () => void
  dataTestId?: string
  rowTestId?: string
}

function detail(record: ReportRecordDto): string {
  if (record.amount !== undefined && record.currency) {
    return formatAmount(record.amount, record.currency)
  }
  if (record.days !== undefined) {
    return fill(copy.days, { count: String(record.days) })
  }
  if (record.on) {
    return shortDay(record.on)
  }
  if (record.at) {
    return shortDateTime(record.at)
  }
  return ''
}

/** The records behind one report row (#9290, FR-081). */
export const ReportDrilldown = function ReportDrilldown({
  query,
  row,
  onClose,
  dataTestId,
  rowTestId,
}: ReportDrilldownProps): JSX.Element {
  const records = useReportDrilldown(query, row)
  const data = records.data
  return (
    <section
      className="space-y-4 rounded-xl bg-surface-solid p-4 ring-1 ring-hairline"
      aria-labelledby="insights-report-drilldown-heading"
      data-testid={dataTestId}
    >
      <div className="flex flex-wrap items-baseline justify-between gap-3">
        <h2
          id="insights-report-drilldown-heading"
          className="text-lg font-semibold text-fg"
        >
          {`${copy.metrics[row.metric]}, ${rowPart(row)}`}
        </h2>
        <Button variant="outline" size="sm" onClick={onClose}>
          {copy.drilldown.close}
        </Button>
      </div>
      {records.isPending && <LoadingState />}
      {records.isError && (
        <ErrorState
          message={copy.drilldown.loadFailed}
          onRetry={() => void records.refetch()}
        />
      )}
      {data !== undefined && (
        <>
          <p className="text-sm text-fg-muted" role="status">
            {fill(copy.drilldown.count, { count: String(data.count) })}
            {data.total !== undefined && row.currency
              ? ` · ${fill(copy.drilldown.total, { amount: formatAmount(data.total, row.currency) })}`
              : null}
          </p>
          {data.rows.length === 0 ? (
            <p className="text-sm text-fg-subtle">{copy.drilldown.empty}</p>
          ) : (
            <ul className="divide-y divide-hairline">
              {data.rows.map((record, index) => (
                <li
                  key={`${record.id}-${index}`}
                  className="flex justify-between gap-4 py-2 text-sm"
                  data-testid={rowTestId}
                >
                  <span className="text-fg">
                    {record.label ?? copy.drilldown.unnamed}
                  </span>
                  <span className="text-fg-muted tabular-nums">
                    {detail(record)}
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
