import type {
  BookingDto,
  BookingRulesDto,
  PrivateSlotDto,
  TrialSessionDto,
} from '@/types/booking'
import { BOOTSTRAP_LOCATION_ID } from '@/types/organisation'

export const SESSION_ID = 'c60000000000000000000001'
const RULE =
  'Cancel at least 12 hours before class. A later cancellation or a no-show uses a class from your pack.'

export function createBookableSession(
  overrides: Partial<TrialSessionDto> = {}
): TrialSessionDto {
  return {
    sessionId: SESSION_ID,
    classId: 'c50000000000000000000001',
    className: 'Fundamentals',
    locationId: BOOTSTRAP_LOCATION_ID,
    startsAt: '2026-06-02T18:00:00Z',
    endsAt: '2026-06-02T19:00:00Z',
    placesLeft: 4,
    ...overrides,
  }
}

export function createBooking(overrides: Partial<BookingDto> = {}): BookingDto {
  return {
    id: 'c70000000000000000000001',
    sessionId: SESSION_ID,
    privateSlotId: null,
    locationId: BOOTSTRAP_LOCATION_ID,
    memberId: 'c10000000000000000000001',
    memberName: 'Aoife Byrne',
    trial: false,
    className: 'Fundamentals',
    startsAt: '2026-06-02T18:00:00Z',
    endsAt: '2026-06-02T19:00:00Z',
    state: 'booked',
    waitlistPosition: null,
    rule: RULE,
    fee: null,
    currency: 'EUR',
    payment: null,
    version: 0,
    ...overrides,
  }
}

export function createBookingRules(
  overrides: Partial<BookingRulesDto> = {}
): BookingRulesDto {
  return {
    locationId: BOOTSTRAP_LOCATION_ID,
    cancelWindowHours: 12,
    lateRule: 'useCredit',
    lateFee: 0,
    currency: 'EUR',
    waitlistCutOffHours: 2,
    trialLimit: 1,
    description: RULE,
    version: 1,
    ...overrides,
  }
}

export function createPrivateSlot(
  overrides: Partial<PrivateSlotDto> = {}
): PrivateSlotDto {
  return {
    id: 'c80000000000000000000001',
    coachId: 'c90000000000000000000001',
    coachName: 'Ciarán Walsh',
    locationId: BOOTSTRAP_LOCATION_ID,
    startsAt: '2026-06-03T10:00:00Z',
    durationMinutes: 60,
    price: 5000,
    currency: 'EUR',
    state: 'open',
    version: 0,
    ...overrides,
  }
}
