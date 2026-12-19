import type { PaginatedResponse } from '@/types/common'

/** A member as `GET /api/v1/member/admin` returns it. Contact fields are omitted when the caller may not see them. */
export interface MemberDto {
  id: string
  name: string
  email?: string
  phone?: string
  dateOfBirth?: string
  homeLocationId: string
  payerId?: string
  guardianIds?: string[]
  athleteId?: string
  state: string
  version: number
}

/** A plan as `GET /api/v1/membership-plan/admin` returns it. */
export interface MembershipPlanDto {
  id: string
  name: string
  kind: string
  locationIds: string[]
  active: boolean
  version: number
}

/** A membership as `GET /api/v1/membership/admin` returns it. */
export interface MembershipDto {
  id: string
  memberId: string
  planId: string
  soldAtLocationId: string
  startsOn: string
  endsOn?: string
  state: string
  classesLeft?: number
  nextBillingOn?: string
  billingMode: string
  version: number
}

/** A class as `GET /api/v1/timetable/admin/class` returns it. */
export interface TimetableClassDto {
  id: string
  locationId: string
  name: string
  discipline: string
  weekday: number
  startsAt: string
  durationMinutes: number
  booking: string
  active: boolean
  version: number
  /** How many usually come to a class with no capacity; attendance analytics measures fill against it (slice S10). */
  usualSize?: number
}

/** A session as `GET /api/v1/timetable/admin/session` returns it. */
export interface ClassSessionDto {
  id: string
  classId: string
  locationId: string
  startsAt: string
  endsAt: string
  booked: number
  state: string
  version: number
}

/** A hand payment. There is no client secret. */
export interface ManualPaymentDto {
  id: string
  membershipId: string
  memberId: string
  locationId: string
  processor: string
  method?: string
  amount: number
  currency: string
  status: string
  version: number
}

/** `POST /api/v1/member/admin/{id}/payment`. Amount is minor units. */
export interface RecordPaymentCommand {
  membershipId: string
  amount: number
  paidOn: string
  method: 'cash' | 'bankTransfer' | 'other'
}

export type MemberPage = PaginatedResponse<MemberDto>
export type PlanPage = PaginatedResponse<MembershipPlanDto>
export type MembershipPage = PaginatedResponse<MembershipDto>
export type ClassPage = PaginatedResponse<TimetableClassDto>
