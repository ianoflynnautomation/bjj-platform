import type { PaginatedResponse } from '@/types/common'
import type {
  ClassSessionDto,
  MemberDto,
  MembershipDto,
  MembershipPlanDto,
  TimetableClassDto,
} from '@/types/gym'
import type {
  BeltSystemDto,
  MemberBeltsDto,
  ProgressDto,
  PromotionDto,
  RankRequirementDto,
  ReadinessDto,
} from '@/types/belts'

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

// Belt tracking (spec 010 slice S4).

const ADULT_SYSTEM = 'c40000000000000000000101'

export function createBeltSystem(
  overrides: Partial<BeltSystemDto> = {}
): BeltSystemDto {
  return {
    id: ADULT_SYSTEM,
    name: 'Adult',
    kind: 'adult',
    ranks: [
      { key: 'white', name: 'White', colour: '#FFFFFF', stripes: 4, order: 1 },
      { key: 'blue', name: 'Blue', colour: '#1D4ED8', stripes: 4, order: 2 },
      { key: 'black', name: 'Black', colour: '#000000', stripes: 0, order: 3 },
    ],
    locationIds: [DUBLIN],
    version: 0,
    ...overrides,
  }
}

export function createRankRequirement(
  overrides: Partial<RankRequirementDto> = {}
): RankRequirementDto {
  return {
    id: 'c40000000000000000000201',
    beltSystemId: ADULT_SYSTEM,
    fromRank: 'blue',
    fromStripes: 0,
    toRank: 'blue',
    toStripes: 1,
    minClasses: 30,
    curriculumItemIds: [],
    ...overrides,
  }
}

export function createReadiness(
  overrides: Partial<ReadinessDto> = {}
): ReadinessDto {
  return {
    memberId: 'c10000000000000000000001',
    memberName: 'Aoife Byrne',
    beltSystemId: ADULT_SYSTEM,
    beltSystemName: 'Adult',
    locationId: DUBLIN,
    rank: 'blue',
    rankName: 'Blue',
    stripes: 0,
    since: '2026-01-10',
    next: { rank: 'blue', rankName: 'Blue', colour: '#1D4ED8', stripes: 1 },
    ready: true,
    met: [{ requirement: 'minClasses', required: 30, actual: 30 }],
    missing: [],
    ...overrides,
  }
}

export function createPromotion(
  overrides: Partial<PromotionDto> = {}
): PromotionDto {
  return {
    id: 'c40000000000000000000311',
    memberId: 'c10000000000000000000001',
    beltSystemId: ADULT_SYSTEM,
    fromRank: 'blue',
    fromStripes: 0,
    toRank: 'blue',
    toRankName: 'Blue',
    toStripes: 1,
    on: '2026-05-31',
    byStaffId: '5eed00000000000000000004',
    byName: 'Colm Coach',
    locationId: DUBLIN,
    source: 'coach',
    ...overrides,
  }
}

export function createMemberBelts(
  overrides: Partial<MemberBeltsDto> = {}
): MemberBeltsDto {
  return {
    memberId: 'c10000000000000000000001',
    ranks: [
      {
        beltSystemId: ADULT_SYSTEM,
        beltSystemName: 'Adult',
        rank: 'blue',
        rankName: 'Blue',
        colour: '#1D4ED8',
        stripes: 1,
        since: '2026-05-31',
      },
    ],
    promotions: [createPromotion()],
    ...overrides,
  }
}

export function createProgress(
  overrides: Partial<ProgressDto> = {}
): ProgressDto {
  return {
    beltSystemId: ADULT_SYSTEM,
    beltSystemName: 'Adult',
    rank: 'blue',
    rankName: 'Blue',
    colour: '#1D4ED8',
    stripes: 1,
    since: '2026-05-31',
    next: { rank: 'blue', rankName: 'Blue', colour: '#1D4ED8', stripes: 2 },
    requirementsSet: true,
    ready: false,
    met: [{ requirement: 'minWeeksAtRank', required: 4, actual: 6 }],
    missing: [{ requirement: 'minClasses', required: 30, actual: 12 }],
    history: [createPromotion()],
    ...overrides,
  }
}
