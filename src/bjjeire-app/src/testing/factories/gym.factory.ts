import type { PaginatedResponse } from '@/types/common'
import type {
  ClassSessionDto,
  MemberDto,
  MembershipDto,
  MembershipPlanDto,
  TimetableClassDto,
} from '@/types/gym'

const DUBLIN = 'bbbbbbbbbbbbbbbbbbbbbbbb'

export function createMember(overrides: Partial<MemberDto> = {}): MemberDto {
  return {
    id: 'c10000000000000000000001',
    name: 'Aoife Byrne',
    email: 'aoife.byrne@example.test',
    homeLocationId: DUBLIN,
    state: 'active',
    version: 0,
    ...overrides,
  }
}

export function createMembershipPlan(
  overrides: Partial<MembershipPlanDto> = {}
): MembershipPlanDto {
  return {
    id: 'c10000000000000000000011',
    name: 'Monthly',
    kind: 'recurring',
    locationIds: [DUBLIN],
    active: true,
    version: 0,
    ...overrides,
  }
}

export function createMembership(
  overrides: Partial<MembershipDto> = {}
): MembershipDto {
  return {
    id: 'c10000000000000000000031',
    memberId: 'c10000000000000000000001',
    planId: 'c10000000000000000000011',
    soldAtLocationId: DUBLIN,
    startsOn: '2026-05-31',
    state: 'active',
    billingMode: 'manual',
    version: 0,
    ...overrides,
  }
}

export function createTimetableClass(
  overrides: Partial<TimetableClassDto> = {}
): TimetableClassDto {
  return {
    id: 'c10000000000000000000021',
    locationId: DUBLIN,
    name: 'Sunday Gi',
    discipline: 'gi',
    weekday: 7,
    startsAt: '19:00',
    durationMinutes: 90,
    booking: 'optional',
    active: true,
    version: 0,
    ...overrides,
  }
}

export function createClassSession(
  overrides: Partial<ClassSessionDto> = {}
): ClassSessionDto {
  return {
    id: 'c10000000000000000000041',
    classId: 'c10000000000000000000021',
    locationId: DUBLIN,
    startsAt: '2026-05-31T18:00:00Z',
    endsAt: '2026-05-31T19:30:00Z',
    booked: 0,
    state: 'scheduled',
    version: 0,
    ...overrides,
  }
}

export function createGymPage<T>(rows: T[]): PaginatedResponse<T> {
  return {
    data: rows,
    pagination: {
      totalItems: rows.length,
      currentPage: 1,
      pageSize: 20,
      totalPages: rows.length === 0 ? 0 : 1,
      hasNextPage: false,
      hasPreviousPage: false,
      nextPageUrl: null,
      previousPageUrl: null,
    },
  }
}
