/** Booking (spec 010 slice S7). Amounts are minor units of `currency`. */

export type BookingState =
  | 'booked'
  | 'waitlisted'
  | 'cancelled'
  | 'lateCancelled'
  | 'attended'
  | 'noShow'

export interface BookingDto {
  id: string
  sessionId?: string | null
  privateSlotId?: string | null
  locationId: string
  memberId?: string | null
  memberName?: string | null
  trial: boolean
  className?: string | null
  startsAt: string
  endsAt: string
  state: BookingState
  /** 1 for the first person waiting; only while waitlisted. */
  waitlistPosition?: number | null
  /** The cancellation rule shown when it was booked. */
  rule?: string | null
  fee?: number | null
  currency: string
  /** Private lessons only. */
  payment?: 'toPay' | 'invoiced' | 'free' | null
  version: number
}

export interface BookCommand {
  sessionId: string
  memberId?: string
  waitlist?: boolean
}

export type LateRule = 'none' | 'useCredit' | 'fee'

export interface BookingRulesDto {
  locationId: string
  cancelWindowHours: number
  lateRule: LateRule
  lateFee: number
  currency: string
  waitlistCutOffHours: number
  trialLimit: number
  /** The sentence members are shown when booking. */
  description: string
  version: number
}

export interface SaveBookingRulesCommand {
  cancelWindowHours: number
  lateRule: LateRule
  lateFee: number
  waitlistCutOffHours: number
  trialLimit: number
  version: number
}

export interface PrivateSlotDto {
  id: string
  coachId: string
  coachName?: string | null
  locationId: string
  startsAt: string
  durationMinutes: number
  price: number
  currency: string
  state: 'open' | 'booked'
  version: number
}

export interface SavePrivateSlotCommand {
  locationId: string
  coachId: string
  startsAt: string
  durationMinutes: number
  price: number
}

/** A session a visitor or member may book. `placesLeft` is absent when the class has no capacity. */
export interface TrialSessionDto {
  sessionId: string
  classId: string
  className: string
  locationId: string
  startsAt: string
  endsAt: string
  placesLeft?: number | null
}

export interface TrialCommand {
  sessionId: string
  name: string
  email: string
}

export interface TrialResultDto {
  bookingId: string
  sessionId: string
  className: string
  startsAt: string
}
