import type { PaginatedResponse } from '@/types/common'

/** Hours a plan covers at one location. Weekday is ISO: 1 Monday … 7 Sunday. */
export interface AccessWindowDto {
  locationId: string
  weekday: number
  from: string
  to: string
}

/** What the tablet caches so it can refuse offline. No member name. */
export interface KioskMembershipDto {
  state: string
  planId: string
  kind: string
  locationIds: string[]
  anyOpenHours: boolean
  accessWindows: AccessWindowDto[]
  classesLeft?: number | null
  nextBillingOn?: string | null
}

export interface KioskCodeDto {
  memberId: string
  code: string
  memberships: KioskMembershipDto[]
}

export interface KioskSessionDto {
  id: string
  name: string
  startsAt: string
  endsAt: string
}

/** `GET /api/v1/attendance/kiosk/today`. */
export interface KioskTodayDto {
  locationId: string
  timeZone: string
  pastDueRefuses: boolean
  pastDueRefuseAfterDays: number
  sessions: KioskSessionDto[]
  codes: KioskCodeDto[]
}

export interface CheckInCommand {
  code: string
  sessionId?: string
  opId: string
  at: string
}

export interface CheckInResultDto {
  outcome: string
  reason?: string | null
  memberId?: string | null
  memberName?: string | null
  attendanceId?: string | null
  accessEventId?: string | null
  opId: string
}

export interface KioskPairResultDto {
  id: string
  locationId: string
  name: string
  deviceToken: string
}

export interface AttendanceRowDto {
  id: string
  memberId: string
  memberName?: string | null
  sessionId?: string | null
  className?: string | null
  startsAt?: string | null
  locationId: string
  at: string
  sessionDate: string
  method: string
  opId: string
  overrideBy?: string | null
  overrideReason?: string | null
}

/** `GET /api/v1/attendance/admin/refusal`. A refusal staff can still override. */
export interface RefusalDto {
  id: string
  memberId: string
  memberName?: string | null
  locationId: string
  sessionId?: string | null
  className?: string | null
  startsAt?: string | null
  at: string
  reason: string
}

export type AttendancePage = PaginatedResponse<AttendanceRowDto>

export interface AccessEventRowDto {
  id: string
  memberId?: string | null
  memberName?: string | null
  checkInPointId?: string | null
  checkInPointName?: string | null
  locationId: string
  sessionId?: string | null
  at: string
  outcome: string
  reason?: string | null
  opId: string
}

export type AccessLogPage = PaginatedResponse<AccessEventRowDto>
