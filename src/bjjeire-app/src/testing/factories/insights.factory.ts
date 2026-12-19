import type {
  ClassFillDto,
  ClassFillReportDto,
  ForecastDto,
  ForecastMonthDto,
  ForecastSeriesDto,
  LocationPeakHoursDto,
  PeakHoursDto,
  ReportDrilldownDto,
  ReportDto,
  ReportMetricKey,
  ReportRecordDto,
  ReportRowDto,
  ReportScheduleDto,
  DashboardDrilldownDto,
  DashboardFigureDto,
  DashboardFigureKey,
  DashboardRowDto,
  DashboardTrendPointDto,
  GymDashboardDto,
  MemberHealthDto,
  MemberHealthRowDto,
  MemberInsightsDto,
  MemberInsightsLookBackDto,
} from '@/types/insights'

const DUBLIN = 'bbbbbbbbbbbbbbbbbbbbbbbb'

export function createDashboardFigure(
  key: DashboardFigureKey,
  value: number,
  overrides: Partial<DashboardFigureDto> = {}
): DashboardFigureDto {
  return { key, version: 1, value, ...overrides }
}

export function createSessionRow(
  overrides: Partial<DashboardRowDto> = {}
): DashboardRowDto {
  return {
    id: 'd50000000000000000000101',
    label: 'Fundamentals',
    locationId: DUBLIN,
    startsAt: '2026-05-31T17:00:00Z',
    endsAt: '2026-05-31T18:00:00Z',
    capacity: 20,
    checkIns: 2,
    ...overrides,
  }
}

export function createMemberRow(
  overrides: Partial<DashboardRowDto> = {}
): DashboardRowDto {
  return {
    id: 'd50000000000000000000201',
    label: 'Aoife Byrne',
    locationId: DUBLIN,
    memberId: 'd50000000000000000000201',
    at: '2026-05-26T09:00:00Z',
    ...overrides,
  }
}

/** Seven days ending on Sunday 31 May 2026. */
export function createCheckInTrend(
  values: number[] = [5, 8, 0, 6, 9, 1, 4]
): DashboardTrendPointDto[] {
  return values.map((value, index) => ({
    day: `2026-05-${String(25 + index).padStart(2, '0')}`,
    value,
  }))
}

/** An owner's dashboard with Gym and Attendance on, Billing off. */
export function createGymDashboard(
  overrides: Partial<GymDashboardDto> = {}
): GymDashboardDto {
  return {
    day: '2026-05-31',
    locationIds: [DUBLIN],
    figures: [
      createDashboardFigure('sessions', 1),
      createDashboardFigure('checkIns', 3),
      createDashboardFigure('activeMembers', 42),
      createDashboardFigure('newMembers', 2),
      createDashboardFigure('newTrials', 1),
    ],
    sessions: [createSessionRow()],
    checkInTrend: createCheckInTrend(),
    ...overrides,
  }
}

export function createDashboardDrilldown(
  key: DashboardFigureKey,
  rows: DashboardRowDto[],
  overrides: Partial<DashboardDrilldownDto> = {}
): DashboardDrilldownDto {
  return { key, version: 1, count: rows.length, rows, ...overrides }
}

// --- Reports and attendance analytics (slice S10) ---

export function createReportRow(
  metric: ReportMetricKey,
  value: number,
  overrides: Partial<ReportRowDto> = {}
): ReportRowDto {
  return { metric, version: 1, value, count: value, ...overrides }
}

export function createReport(overrides: Partial<ReportDto> = {}): ReportDto {
  return {
    report: 'revenue',
    from: '2026-05-01',
    to: '2026-05-31',
    locationIds: [DUBLIN],
    dimension: 'plan',
    rows: [
      createReportRow('revenue', 12000, { count: 3, currency: 'EUR' }),
      createReportRow('revenue', 9000, {
        count: 2,
        currency: 'EUR',
        dimension: 'plan',
        key: 'd50000000000000000000301',
        label: 'Adults monthly',
      }),
      createReportRow('revenue', 3000, {
        count: 1,
        currency: 'EUR',
        dimension: 'plan',
        key: 'none',
      }),
    ],
    ...overrides,
  }
}

export function createReportRecord(
  overrides: Partial<ReportRecordDto> = {}
): ReportRecordDto {
  return {
    id: 'd50000000000000000000401',
    label: 'Aoife Byrne',
    locationId: DUBLIN,
    at: '2026-05-12T10:00:00Z',
    amount: 4500,
    currency: 'EUR',
    ...overrides,
  }
}

export function createReportDrilldown(
  metric: ReportMetricKey,
  rows: ReportRecordDto[],
  overrides: Partial<ReportDrilldownDto> = {}
): ReportDrilldownDto {
  return { metric, version: 1, count: rows.length, rows, ...overrides }
}

export function createReportSchedule(
  overrides: Partial<ReportScheduleDto> = {}
): ReportScheduleDto {
  return {
    id: 'd50000000000000000000501',
    name: 'Weekly revenue',
    report: 'revenue',
    dimension: 'plan',
    locationIds: [],
    recipientStaffIds: ['d50000000000000000000601'],
    cadence: 'weekly',
    day: 1,
    createdBy: 'd50000000000000000000601',
    createdAt: '2026-05-01T09:00:00Z',
    ...overrides,
  }
}

export function createPeakHours(
  overrides: Partial<LocationPeakHoursDto> = {}
): PeakHoursDto {
  return {
    from: '2026-05-01',
    to: '2026-05-31',
    locations: [
      {
        locationId: DUBLIN,
        name: 'Dublin',
        cells: [
          { weekday: 2, hour: 18, value: 12 },
          { weekday: 4, hour: 18, value: 9 },
          { weekday: 6, hour: 10, value: 4 },
        ],
        months: [{ month: '2026-05', value: 25 }],
        busiest: { weekday: 2, hour: 18, value: 12 },
        ...overrides,
      },
    ],
  }
}

export function createClassFill(
  overrides: Partial<ClassFillDto> = {}
): ClassFillDto {
  return {
    classId: 'd50000000000000000000701',
    name: 'Fundamentals',
    locationId: DUBLIN,
    sessions: 4,
    checkIns: 68,
    basis: 'capacity',
    averageFill: 85,
    status: 'fills',
    trend: [
      { weekStart: '2026-05-04', fill: 80 },
      { weekStart: '2026-05-11', fill: 90 },
    ],
    ...overrides,
  }
}

export function createClassFillReport(
  classes: ClassFillDto[],
  overrides: Partial<ClassFillReportDto> = {}
): ClassFillReportDto {
  return {
    from: '2026-05-01',
    to: '2026-05-31',
    below: 25,
    fills: 80,
    classes,
    ...overrides,
  }
}

// --- Revenue forecast (slice S11) ---

export function createForecastMonth(
  overrides: Partial<ForecastMonthDto> = {}
): ForecastMonthDto {
  return {
    month: '2026-06',
    expected: 2_000_000,
    low: 1_800_000,
    high: 2_150_000,
    nextYear: false,
    ...overrides,
  }
}

export function createForecastSeries(
  overrides: Partial<ForecastSeriesDto> = {}
): ForecastSeriesDto {
  return {
    currency: 'EUR',
    joinerValue: 6000,
    packsPerMonth: 150_000,
    months: [
      createForecastMonth({
        month: '2026-05',
        expected: 120_000,
        low: 100_000,
        high: 130_000,
      }),
      createForecastMonth(),
      createForecastMonth({
        month: '2026-07',
        expected: 2_050_000,
        low: 1_750_000,
        high: 2_300_000,
      }),
    ],
    ...overrides,
  }
}

export function createForecast(
  overrides: Partial<ForecastDto> = {}
): ForecastDto {
  return {
    madeOn: '2026-05-31',
    financialYearEnd: { month: 7, day: 31 },
    throughMonth: '2026-07',
    historyMonths: 14,
    uncertain: false,
    reasons: [],
    locationIds: [DUBLIN],
    basis: {
      memberships: 312,
      frozen: 4,
      churnRate: 250,
      joinersPerMonth: 8.5,
      windowMonths: 12,
    },
    totals: [createForecastSeries()],
    locations: [
      {
        locationId: DUBLIN,
        name: 'Dublin',
        currency: 'EUR',
        noHistory: false,
        months: createForecastSeries().months,
      },
    ],
    ...overrides,
  }
}

// --- Member insights (slice S12) ---

export function createMemberHealthRow(
  overrides: Partial<MemberHealthRowDto> = {}
): MemberHealthRowDto {
  return {
    memberId: 'c10000000000000000000001',
    name: 'Aoife Byrne',
    locationId: DUBLIN,
    label: 'drifting',
    optedOut: false,
    reasons: [{ code: 'attendanceDown', value: 0, usual: 2 }],
    computedOn: '2026-05-31',
    ...overrides,
  }
}

export function createMemberInsights(
  overrides: Partial<MemberInsightsDto> = {}
): MemberInsightsDto {
  return {
    computedOn: '2026-05-31',
    locationIds: [DUBLIN],
    counts: { thriving: 1, steady: 0, drifting: 1, optedOut: 1 },
    members: [
      createMemberHealthRow(),
      createMemberHealthRow({
        memberId: 'c10000000000000000000002',
        name: 'Brian Daly',
        label: 'thriving',
        reasons: [
          { code: 'attendanceUp', value: 4, usual: 4 },
          { code: 'promotionReady' },
          { code: 'streak', value: 8 },
        ],
      }),
      createMemberHealthRow({
        memberId: 'c10000000000000000000003',
        name: 'Ciaran Moore',
        label: null,
        optedOut: true,
        reasons: [],
      }),
    ],
    ...overrides,
  }
}

export function createMemberHealth(
  overrides: Partial<MemberHealthDto> = {}
): MemberHealthDto {
  return {
    memberId: 'c10000000000000000000001',
    name: 'Aoife Byrne',
    locationId: DUBLIN,
    label: 'drifting',
    optedOut: false,
    reasons: [
      { code: 'attendanceDown', value: 0, usual: 2 },
      { code: 'missedBookings', value: 2 },
    ],
    computedOn: '2026-05-31',
    history: [
      { on: '2026-03-02', label: 'steady' },
      { on: '2026-05-20', label: 'drifting' },
    ],
    draft: {
      source: 'template',
      text: "Hi Aoife,\n\nWe've missed you on the mats lately.",
    },
    ...overrides,
  }
}

export function createMemberInsightsLookBack(
  overrides: Partial<MemberInsightsLookBackDto> = {}
): MemberInsightsLookBackDto {
  return {
    from: '2025-12-02',
    to: '2026-03-02',
    labelledDrifting: 12,
    cancelled: 5,
    ...overrides,
  }
}
