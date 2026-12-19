import type { FinancialYearEnd } from '@/types/organisation'

/** A monthly rate in basis points as a percentage, e.g. 250 as 2.5%. */
export function percentFromBasisPoints(basisPoints: number): string {
  return `${new Intl.NumberFormat('en-IE', { maximumFractionDigits: 2 }).format(basisPoints / 100)}%`
}

function twoDigits(value: number): string {
  return String(value).padStart(2, '0')
}

/** The year end the forecast runs to: the year end in its last month's year, e.g. 31 July 2026. */
export function runsToDate(
  yearEnd: FinancialYearEnd,
  throughMonth: string
): string {
  const year = throughMonth.slice(0, 4)
  return longDate(
    `${year}-${twoDigits(yearEnd.month)}-${twoDigits(yearEnd.day)}`
  )
}

/** A day (yyyy-MM-dd) in words, e.g. 31 May 2026. */
export function longDate(day: string): string {
  return new Intl.DateTimeFormat('en-IE', {
    day: 'numeric',
    month: 'long',
    year: 'numeric',
    timeZone: 'UTC',
  }).format(new Date(`${day}T12:00:00Z`))
}

/** A year end without its year, e.g. 30 June. */
export function dayAndMonth(yearEnd: FinancialYearEnd): string {
  return new Intl.DateTimeFormat('en-IE', {
    day: 'numeric',
    month: 'long',
    timeZone: 'UTC',
  }).format(
    new Date(
      `2025-${twoDigits(yearEnd.month)}-${twoDigits(yearEnd.day)}T12:00:00Z`
    )
  )
}

/** A month number's name, 1 January to 12 December. */
export function monthOfYear(month: number): string {
  return new Intl.DateTimeFormat('en-IE', {
    month: 'long',
    timeZone: 'UTC',
  }).format(new Date(`2025-${twoDigits(month)}-15T12:00:00Z`))
}

/** A month (yyyy-MM) shortened for a chart axis, e.g. Jun. */
export function shortMonth(month: string): string {
  return new Intl.DateTimeFormat('en-IE', {
    month: 'short',
    timeZone: 'UTC',
  }).format(new Date(`${month}-15T12:00:00Z`))
}
