import type { AttendanceRowDto, RefusalDto } from '@/types/kiosk'

const DUBLIN = 'bbbbbbbbbbbbbbbbbbbbbbbb'

/** When the class in these rows starts. */
export const CLASS_AT = '2026-05-31T18:00:00Z'

export function createAttendance(
  overrides: Partial<AttendanceRowDto> = {}
): AttendanceRowDto {
  return {
    id: 'c10000000000000000000041',
    memberId: 'c10000000000000000000001',
    memberName: 'Aoife Byrne',
    sessionId: 'c10000000000000000000021',
    className: 'Fundamentals',
    startsAt: CLASS_AT,
    locationId: DUBLIN,
    at: '2026-05-31T17:55:00Z',
    sessionDate: '2026-05-31',
    method: 'kiosk',
    opId: 'op-1',
    ...overrides,
  }
}

export function createRefusal(overrides: Partial<RefusalDto> = {}): RefusalDto {
  return {
    id: 'c10000000000000000000051',
    memberId: 'c10000000000000000000001',
    memberName: 'Aoife Byrne',
    locationId: DUBLIN,
    sessionId: 'c10000000000000000000021',
    className: 'Fundamentals',
    startsAt: CLASS_AT,
    at: '2026-05-31T17:55:00Z',
    reason: 'notCovered',
    ...overrides,
  }
}
