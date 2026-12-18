/**
 * The today screen (spec 010 slice S5, `GET /api/v1/dashboard/admin`). A
 * figure whose feature is off is absent from `figures`, never zero (#9283).
 */

/** The catalogue metrics the dashboard shows (ADR-0034). */
export const DASHBOARD_FIGURE_KEYS = [
  'sessions',
  'checkIns',
  'activeMembers',
  'newMembers',
  'newTrials',
  'revenue',
  'failedPayments',
] as const

export type DashboardFigureKey = (typeof DASHBOARD_FIGURE_KEYS)[number]

export interface DashboardFigureDto {
  key: DashboardFigureKey
  version: number
  /** A count, or for revenue an amount in the currency's minor unit. */
  value: number
  /** Revenue only. */
  currency?: string
  /** Revenue only: last month's whole amount. */
  previous?: number
}

/** One record behind a figure. Which fields are present depends on the figure. */
export interface DashboardRowDto {
  id: string
  label?: string
  locationId?: string
  memberId?: string
  at?: string
  on?: string
  startsAt?: string
  endsAt?: string
  capacity?: number
  /** Only where Booking is on. */
  booked?: number
  /** Only where Attendance is on. */
  checkIns?: number
  amount?: number
  currency?: string
}

export interface DashboardTrendPointDto {
  day: string
  value: number
}

export interface GymDashboardDto {
  day: string
  locationIds: string[]
  figures: DashboardFigureDto[]
  /** Absent when the timetable is off everywhere in scope. */
  sessions?: DashboardRowDto[]
  /** The last seven days of check-ins; absent with Attendance off. */
  checkInTrend?: DashboardTrendPointDto[]
}

/** `GET /api/v1/dashboard/admin/figure/{key}`: the records a figure counts (FR-081). */
export interface DashboardDrilldownDto {
  key: DashboardFigureKey
  version: number
  count: number
  /** Revenue only: the rows' amounts summed, which is the figure. */
  total?: number
  currency?: string
  rows: DashboardRowDto[]
}

/** Which figure's records to list. */
export interface DashboardFigureRef {
  key: DashboardFigureKey
  currency?: string
}
