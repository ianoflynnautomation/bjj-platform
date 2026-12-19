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
  'membersDrifting',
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

// --- Reports (spec 010 slice S10, `GET /api/v1/report/admin/{report}`) ---

export const REPORT_KINDS = ['revenue', 'retention', 'attendance'] as const
export type ReportKind = (typeof REPORT_KINDS)[number]

export const REVENUE_DIMENSIONS = [
  'location',
  'plan',
  'item',
  'method',
] as const
export type RevenueDimension = (typeof REVENUE_DIMENSIONS)[number]

/** The catalogue metrics reports show (ADR-0034). */
export type ReportMetricKey =
  | 'revenue'
  | 'joins'
  | 'cancellations'
  | 'activeAtStart'
  | 'churnRate'
  | 'averageMembershipDays'
  | 'retentionByJoinMonth'
  | 'checkIns'

/** One figure of a report. Its list is the drill-down with the same metric, dimension, key and currency. */
export interface ReportRowDto {
  metric: ReportMetricKey
  version: number
  /** Absent for a total. */
  dimension?: string
  /** Absent for a total. */
  key?: string
  /** A location's or plan's name. */
  label?: string
  /** A count, an amount in the minor unit, basis points (churn) or days. */
  value: number
  /** How many records are behind it. */
  count: number
  /** The churn rate's memberships at the start. */
  base?: number
  /** Revenue only. */
  currency?: string
}

export interface ReportDto {
  report: ReportKind
  from: string
  to: string
  locationIds: string[]
  /** Revenue only. */
  dimension?: RevenueDimension
  rows: ReportRowDto[]
}

/** What a report is asked for. */
export interface ReportQuery {
  report: ReportKind
  from: string
  to: string
  /** None means every location the staff member works at. */
  locationIds: string[]
  dimension?: RevenueDimension
}

/** One record behind a report figure. Which fields are present depends on the metric. */
export interface ReportRecordDto {
  id: string
  label?: string
  locationId?: string
  memberId?: string
  at?: string
  on?: string
  amount?: number
  currency?: string
  state?: string
  days?: number
}

/** `GET /api/v1/report/admin/drilldown`: the records behind one row (FR-081). */
export interface ReportDrilldownDto {
  metric: ReportMetricKey
  version: number
  count: number
  /** Revenue only, when the records hold one currency. */
  total?: number
  currency?: string
  rows: ReportRecordDto[]
}

export const REPORT_CADENCES = ['weekly', 'monthly'] as const
export type ReportCadence = (typeof REPORT_CADENCES)[number]

export interface ReportScheduleDto {
  id: string
  name: string
  report: ReportKind
  dimension?: RevenueDimension
  locationIds: string[]
  recipientStaffIds: string[]
  cadence: ReportCadence
  /** Weekly: 1 Monday to 7 Sunday. Monthly: 1 to 28. */
  day: number
  lastSentPeriod?: string
  createdBy: string
  createdAt: string
}

export interface ReportScheduleCommand {
  name: string
  report: ReportKind
  dimension?: RevenueDimension
  locationIds: string[]
  recipientStaffIds: string[]
  cadence: ReportCadence
  day: number
}

// --- Attendance analytics (spec 010 slice S10, `GET /api/v1/attendance-analytics/admin/*`) ---

export interface PeakHourCellDto {
  /** 1 Monday to 7 Sunday. */
  weekday: number
  /** 0 to 23, local time of the check-in. */
  hour: number
  value: number
}

export interface MonthTotalDto {
  /** yyyy-MM */
  month: string
  value: number
}

export interface LocationPeakHoursDto {
  locationId: string
  name?: string
  cells: PeakHourCellDto[]
  months: MonthTotalDto[]
  busiest?: PeakHourCellDto
}

export interface PeakHoursDto {
  from: string
  to: string
  locations: LocationPeakHoursDto[]
}

export interface WeekFillDto {
  weekStart: string
  fill: number
}

export type ClassFillStatus = 'fills' | 'under' | 'between'

export interface ClassFillDto {
  classId: string
  name?: string
  locationId: string
  sessions: number
  checkIns: number
  /** Absent for a class with neither a capacity nor a usual size. */
  basis?: 'capacity' | 'usualSize'
  averageFill?: number
  status?: ClassFillStatus
  trend: WeekFillDto[]
}

export interface ClassFillReportDto {
  from: string
  to: string
  below: number
  fills: number
  classes: ClassFillDto[]
}

/** What attendance analytics is asked for. */
export interface AnalyticsQuery {
  from: string
  to: string
  locationIds: string[]
}

// --- Revenue forecast (slice S11) ---

/** One month of the forecast, in minor units. */
export interface ForecastMonthDto {
  /** `yyyy-MM`. */
  month: string
  expected: number
  low: number
  high: number
  /** In the next financial year, shown in the last month of this one. */
  nextYear: boolean
}

export interface ForecastSeriesDto {
  currency: string
  joinerValue: number
  packsPerMonth: number
  months: ForecastMonthDto[]
}

export interface ForecastLocationDto {
  locationId: string
  name?: string
  currency: string
  /** No billing before this month: renewals only, and not in the totals. */
  noHistory: boolean
  months: ForecastMonthDto[]
}

export interface ForecastBasisDto {
  memberships: number
  frozen: number
  /** Monthly, in basis points. */
  churnRate: number
  joinersPerMonth: number
  windowMonths: number
}

export type ForecastReason = 'historyShort'

export interface NewLocationWhatIf {
  /** `yyyy-MM`. */
  opensIn: string
  joinersPerMonth: number
  /** Minor units. */
  monthlyPrice: number
  currency: string
}

export interface ForecastWhatIfCommand {
  locationIds?: string[]
  pricePercent?: number
  joinersPercent?: number
  cancellationsPercent?: number
  newLocation?: NewLocationWhatIf
}

export interface ForecastWhatIfDto {
  changes: ForecastWhatIfCommand
  totals: ForecastSeriesDto[]
}

export interface ForecastDto {
  madeOn: string
  financialYearEnd: { month: number; day: number }
  throughMonth: string
  historyMonths: number
  uncertain: boolean
  reasons: ForecastReason[]
  locationIds: string[]
  basis: ForecastBasisDto
  totals: ForecastSeriesDto[]
  locations: ForecastLocationDto[]
  whatIf?: ForecastWhatIfDto
}

// --- Member insights (spec 010 slice S12, `GET /api/v1/member-insights/admin`) ---

export const HEALTH_LABELS = ['drifting', 'thriving', 'steady'] as const

export type HealthLabel = (typeof HEALTH_LABELS)[number]

export type HealthReasonCode =
  | 'attendanceDown'
  | 'attendanceUsual'
  | 'attendanceUp'
  | 'missedBookings'
  | 'failedPayments'
  | 'frozen'
  | 'noRecentPromotion'
  | 'promotionReady'
  | 'streak'
  | 'longTenure'

export interface HealthReasonDto {
  code: HealthReasonCode
  /** Check-ins a week, a count, or weeks. */
  value?: number | null
  /** Their usual check-ins a week, or the organisation's usual weeks between promotions. */
  usual?: number | null
}

export interface MemberHealthRowDto {
  memberId: string
  name: string
  locationId: string
  /** Absent when the member opted out. */
  label?: HealthLabel | null
  optedOut: boolean
  reasons: HealthReasonDto[]
  computedOn: string
}

export interface MemberInsightsCountsDto {
  thriving: number
  steady: number
  drifting: number
  optedOut: number
}

export interface MemberInsightsDto {
  /** Absent before the first nightly run. */
  computedOn?: string | null
  locationIds: string[]
  counts: MemberInsightsCountsDto
  members: MemberHealthRowDto[]
}

/** A history entry may also say the member was no longer labelled from that day. */
export type HealthHistoryLabel = HealthLabel | 'unlabelled'

export interface HealthHistoryDto {
  on: string
  label: HealthHistoryLabel
}

export interface HealthDraftDto {
  /** `template` until the member insights agent drafts it (slice S13). */
  source: string
  text: string
}

export interface MemberHealthDto {
  memberId: string
  name: string
  locationId: string
  label?: HealthLabel | null
  optedOut: boolean
  reasons: HealthReasonDto[]
  computedOn: string
  history: HealthHistoryDto[]
  /** A drifting member only. Nothing is sent from the API. */
  draft?: HealthDraftDto | null
}

export interface MemberInsightsLookBackDto {
  from: string
  to: string
  labelledDrifting: number
  cancelled: number
}

/** `GET`, `PUT /api/v1/me/insights-opt-out`: the member's own choice, never a label. */
export interface InsightsOptOutDto {
  optOut: boolean
}
