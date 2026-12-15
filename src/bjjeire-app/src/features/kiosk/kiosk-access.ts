import type {
  AccessWindowDto,
  KioskMembershipDto,
  KioskTodayDto,
} from '@/types/kiosk'

export interface OfflineDecision {
  outcome: 'allowed' | 'refused'
  reason: string | null
}

const FROZEN = 'frozen'
const CANCELLED = 'cancelled'
const PAST_DUE = 'pastDue'
const OUTSIDE_HOURS = 'outsideHours'
const NOT_COVERED = 'notCovered'
const UNKNOWN_CODE = 'unknownCode'
const CLASS_PACK = 'classPack'

const WEEKDAY: Record<string, number> = {
  Mon: 1,
  Tue: 2,
  Wed: 3,
  Thu: 4,
  Fri: 5,
  Sat: 6,
  Sun: 7,
}

/**
 * The same decision the API makes, from the rules the tablet cached (spec 010, #9223).
 * An allowing membership wins. Otherwise the strongest refusal wins.
 */
export function decideOffline(
  rules: KioskTodayDto | null,
  code: string,
  sessionId: string | undefined,
  at: string
): OfflineDecision {
  if (rules === null) {
    return refuse(UNKNOWN_CODE)
  }
  const match = rules.codes.find(entry => entry.code === code)
  if (match === undefined) {
    return refuse(UNKNOWN_CODE)
  }
  if (
    sessionId !== undefined &&
    !rules.sessions.some(session => session.id === sessionId)
  ) {
    return refuse(NOT_COVERED)
  }
  const when = new Date(at)
  let strongest = refuse(NOT_COVERED)
  for (const membership of match.memberships) {
    const decision = one(rules, membership, when, sessionId !== undefined)
    if (decision.outcome === 'allowed') {
      return decision
    }
    if (rank(decision.reason) > rank(strongest.reason)) {
      strongest = decision
    }
  }
  return strongest
}

function one(
  rules: KioskTodayDto,
  membership: KioskMembershipDto,
  at: Date,
  sessionCheckIn: boolean
): OfflineDecision {
  if (!membership.locationIds.includes(rules.locationId)) {
    return refuse(NOT_COVERED)
  }
  const blocked = stateDecision(rules, membership, at)
  if (blocked !== null) {
    return blocked
  }
  if (
    sessionCheckIn &&
    membership.kind === CLASS_PACK &&
    (membership.classesLeft === null ||
      membership.classesLeft === undefined ||
      membership.classesLeft <= 0)
  ) {
    return refuse(NOT_COVERED)
  }
  if (!withinHours(rules, membership, at)) {
    return refuse(OUTSIDE_HOURS)
  }
  return { outcome: 'allowed', reason: null }
}

function stateDecision(
  rules: KioskTodayDto,
  membership: KioskMembershipDto,
  at: Date
): OfflineDecision | null {
  const state = membership.state
  if (state === FROZEN) {
    return refuse(FROZEN)
  }
  if (state === CANCELLED || state === 'ended') {
    return refuse(CANCELLED)
  }
  if (state === PAST_DUE) {
    return pastDueBlocks(rules, membership, at) ? refuse(PAST_DUE) : null
  }
  if (state === 'active' || state === 'trial' || state === 'cancelling') {
    return null
  }
  return refuse(NOT_COVERED)
}

function pastDueBlocks(
  rules: KioskTodayDto,
  membership: KioskMembershipDto,
  at: Date
): boolean {
  if (!rules.pastDueRefuses) {
    return false
  }
  const billing = membership.nextBillingOn
  if (billing === null || billing === undefined || billing === '') {
    return true
  }
  const local = localDate(at, rules.timeZone)
  return local >= plusDays(billing, rules.pastDueRefuseAfterDays)
}

function withinHours(
  rules: KioskTodayDto,
  membership: KioskMembershipDto,
  at: Date
): boolean {
  if (membership.anyOpenHours || membership.accessWindows.length === 0) {
    return true
  }
  const local = zoned(at, rules.timeZone)
  return membership.accessWindows.some(window =>
    windowMatches(window, rules.locationId, local.weekday, local.minutes)
  )
}

function windowMatches(
  window: AccessWindowDto,
  locationId: string,
  weekday: number,
  minutes: number
): boolean {
  if (window.locationId !== locationId || window.weekday !== weekday) {
    return false
  }
  const from = minutesOf(window.from)
  const to = minutesOf(window.to)
  if (from === null || to === null || to <= from) {
    return false
  }
  return minutes >= from && minutes < to
}

function zoned(
  at: Date,
  timeZone: string
): { weekday: number; minutes: number } {
  const parts = new Intl.DateTimeFormat('en-GB', {
    timeZone,
    weekday: 'short',
    hour: '2-digit',
    minute: '2-digit',
    hourCycle: 'h23',
  }).formatToParts(at)
  const weekday = WEEKDAY[part(parts, 'weekday')] ?? 0
  const hour = Number(part(parts, 'hour'))
  const minute = Number(part(parts, 'minute'))
  return { weekday, minutes: hour * 60 + minute }
}

function localDate(at: Date, timeZone: string): string {
  const parts = new Intl.DateTimeFormat('en-GB', {
    timeZone,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  }).formatToParts(at)
  return `${part(parts, 'year')}-${part(parts, 'month')}-${part(parts, 'day')}`
}

function part(parts: Intl.DateTimeFormatPart[], type: string): string {
  return parts.find(item => item.type === type)?.value ?? ''
}

function minutesOf(value: string): number | null {
  const match = /^(\d{2}):(\d{2})/.exec(value)
  if (match === null) {
    return null
  }
  return Number(match[1]) * 60 + Number(match[2])
}

function plusDays(isoDate: string, days: number): string {
  const [year, month, day] = isoDate.slice(0, 10).split('-').map(Number)
  const utc = new Date(Date.UTC(year, month - 1, day))
  utc.setUTCDate(utc.getUTCDate() + days)
  return utc.toISOString().slice(0, 10)
}

function refuse(reason: string): OfflineDecision {
  return { outcome: 'refused', reason }
}

function rank(reason: string | null): number {
  if (reason === FROZEN) {
    return 5
  }
  if (reason === CANCELLED) {
    return 4
  }
  if (reason === PAST_DUE) {
    return 3
  }
  if (reason === OUTSIDE_HOURS) {
    return 2
  }
  return 1
}
