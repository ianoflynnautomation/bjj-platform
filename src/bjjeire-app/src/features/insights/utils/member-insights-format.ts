import { uiContent } from '@/config/ui-content'
import type {
  HealthHistoryLabel,
  HealthReasonDto,
  MemberHealthRowDto,
} from '@/types/insights'
import { fill } from './dashboard-format'

const copy = uiContent.insights.memberInsights

const WEEKS_A_YEAR = 52

function number(value: number | null | undefined): string {
  return new Intl.NumberFormat('en-IE', { maximumFractionDigits: 1 }).format(
    value ?? 0
  )
}

/** One reason in words, e.g. "Attending 0 a week, down from a usual 2". */
export function reasonText(reason: HealthReasonDto): string {
  const value =
    reason.code === 'longTenure'
      ? number(Math.floor((reason.value ?? 0) / WEEKS_A_YEAR))
      : number(reason.value)
  return fill(copy.reason[reason.code], { value, usual: number(reason.usual) })
}

export function labelText(label: HealthHistoryLabel): string {
  return copy.labels[label]
}

/** What a row is shown as: its label, or that the member opted out. */
export function rowLabel(row: MemberHealthRowDto): string {
  if (row.optedOut || row.label === null || row.label === undefined) {
    return copy.labels.optedOut
  }
  return labelText(row.label)
}
