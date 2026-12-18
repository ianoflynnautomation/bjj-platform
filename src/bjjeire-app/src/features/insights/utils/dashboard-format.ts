import { uiContent } from '@/config/ui-content'
import type { DashboardFigureDto, DashboardFigureKey } from '@/types/insights'

const copy = uiContent.insights.dashboard

/** An amount in the currency's minor unit, as the API sends it. */
export function formatAmount(minor: number, currency: string): string {
  return new Intl.NumberFormat('en-IE', { style: 'currency', currency }).format(
    minor / 100
  )
}

/** The figure's value as shown on its card: a count, or an amount for revenue. */
export function figureValue(figure: DashboardFigureDto): string {
  if (figure.key === 'revenue' && figure.currency) {
    return formatAmount(figure.value, figure.currency)
  }
  return new Intl.NumberFormat('en-IE').format(figure.value)
}

export function figureLabel(key: DashboardFigureKey): string {
  return copy.figures[key]
}

/** A stable key for a figure card: revenue appears once per currency. */
export function figureId(figure: DashboardFigureDto): string {
  return figure.currency ? `${figure.key}:${figure.currency}` : figure.key
}

/** A session's start and end, in the browser's own time, e.g. 18:00 to 19:00. */
export function sessionTime(startsAt?: string, endsAt?: string): string {
  const time = new Intl.DateTimeFormat('en-IE', {
    hour: '2-digit',
    minute: '2-digit',
  })
  if (!startsAt) {
    return ''
  }
  const start = time.format(new Date(startsAt))
  return endsAt
    ? fill(copy.sessions.range, {
        start,
        end: time.format(new Date(endsAt)),
      })
    : start
}

/** A date-time as a short date and time, e.g. 31 May, 09:00. */
export function shortDateTime(at: string): string {
  return new Intl.DateTimeFormat('en-IE', {
    day: 'numeric',
    month: 'short',
    hour: '2-digit',
    minute: '2-digit',
  }).format(new Date(at))
}

/** A local day (YYYY-MM-DD) as its short weekday, e.g. Sun. Read at noon UTC, so no zone moves it a day. */
export function weekday(day: string): string {
  return new Intl.DateTimeFormat('en-IE', {
    weekday: 'short',
    timeZone: 'UTC',
  }).format(new Date(`${day}T12:00:00Z`))
}

/** A local day as a short date, e.g. 31 May. */
export function shortDay(day: string): string {
  return new Intl.DateTimeFormat('en-IE', {
    day: 'numeric',
    month: 'short',
    timeZone: 'UTC',
  }).format(new Date(`${day}T12:00:00Z`))
}

/** Fills `{name}` placeholders in a copy string. */
export function fill(template: string, values: Record<string, string>): string {
  let result = template
  for (const [name, value] of Object.entries(values)) {
    result = result.replaceAll(`{${name}}`, value)
  }
  return result
}
