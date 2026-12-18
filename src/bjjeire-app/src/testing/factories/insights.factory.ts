import type {
  DashboardDrilldownDto,
  DashboardFigureDto,
  DashboardFigureKey,
  DashboardRowDto,
  DashboardTrendPointDto,
  GymDashboardDto,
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
