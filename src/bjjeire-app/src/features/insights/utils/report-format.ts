import { uiContent } from '@/config/ui-content'
import type { ReportRowDto } from '@/types/insights'
import { fill, formatAmount } from './dashboard-format'

const copy = uiContent.insights.reports
const MAX_DAYS = 366
const DAY_MS = 86_400_000

/** A date as YYYY-MM-DD in the browser's own calendar. */
export function isoDay(date: Date): string {
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${date.getFullYear()}-${month}-${day}`
}

/** The last full month before `today`: the default period. */
export function lastMonth(today: Date = new Date()): {
  from: string
  to: string
} {
  const first = new Date(today.getFullYear(), today.getMonth() - 1, 1)
  const last = new Date(today.getFullYear(), today.getMonth(), 0)
  return { from: isoDay(first), to: isoDay(last) }
}

/** Whether `to` is on or after `from` and the period is at most 366 days, as the API requires. */
export function validPeriod(from: string, to: string): boolean {
  if (!/^\d{4}-\d{2}-\d{2}$/u.test(from) || !/^\d{4}-\d{2}-\d{2}$/u.test(to)) {
    return false
  }
  const days =
    (Date.parse(`${to}T00:00:00Z`) - Date.parse(`${from}T00:00:00Z`)) / DAY_MS
  return days >= 0 && days + 1 <= MAX_DAYS
}

/** A month (yyyy-MM) as its name and year, e.g. March 2026. */
export function monthName(month: string): string {
  return new Intl.DateTimeFormat('en-IE', {
    month: 'long',
    year: 'numeric',
    timeZone: 'UTC',
  }).format(new Date(`${month}-15T12:00:00Z`))
}

function partOf(
  table: Record<string, string>,
  key: string
): string | undefined {
  return Object.prototype.hasOwnProperty.call(table, key)
    ? table[key]
    : undefined
}

/** What a row is one part of, in words: a location or plan name, an item, a method, a month. Empty for a total. */
export function rowPart(row: ReportRowDto): string {
  if (row.key === undefined) {
    return row.currency && row.metric === 'revenue'
      ? `${copy.total} (${row.currency})`
      : copy.total
  }
  if (row.label) {
    return row.label
  }
  switch (row.dimension) {
    case 'plan':
      return row.key === 'none' ? copy.noPlan : row.key
    case 'item':
      return partOf(copy.items, row.key) ?? row.key
    case 'method':
      return partOf(copy.methods, row.key) ?? row.key
    case 'joinMonth':
      return monthName(row.key)
    default:
      return row.key
  }
}

/** A row's value as shown: an amount, a percentage, days, a share of a cohort, or a count. */
export function rowValue(row: ReportRowDto): string {
  const number = new Intl.NumberFormat('en-IE')
  switch (row.metric) {
    case 'revenue':
      return row.currency
        ? formatAmount(row.value, row.currency)
        : number.format(row.value)
    case 'churnRate':
      return `${new Intl.NumberFormat('en-IE', { maximumFractionDigits: 2 }).format(row.value / 100)}%`
    case 'averageMembershipDays':
      return fill(copy.days, { count: number.format(row.value) })
    case 'retentionByJoinMonth':
      return fill(copy.stillActive, {
        value: number.format(row.value),
        count: number.format(row.count),
      })
    default:
      return number.format(row.value)
  }
}

/** A stable key for a row. */
export function rowId(row: ReportRowDto): string {
  return [
    row.metric,
    row.dimension ?? '',
    row.key ?? '',
    row.currency ?? '',
  ].join('|')
}
