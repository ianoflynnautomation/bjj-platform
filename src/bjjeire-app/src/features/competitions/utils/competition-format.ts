import { uiContent } from '@/config/ui-content'
import {
  AGE_CATEGORIES,
  BELTS,
  DISCIPLINES,
  GENDERS,
  type DivisionDto,
  type RegistrationState,
  type CompetitionStatus,
} from '@/types/competitions'
import { formatInTimeZone } from '@/utils/dublin-time'
import { IRISH_TIME_ZONE } from '@/features/organisation/utils/hosting-location'

const { registration, details, disciplines, genders } = uiContent.competition

/** `€25.00` from 2500. Money is whole cents everywhere; only display divides. */
export function formatEntryFee(cents: number, currency = 'EUR'): string {
  return new Intl.NumberFormat('en-IE', { style: 'currency', currency }).format(
    cents / 100
  )
}

interface RegistrationFacts {
  status: CompetitionStatus
  registrationState: RegistrationState
  registrationOpensAt: string
  registrationClosesAt: string
  timeZone?: string | null
}

/** Irish time when the location is in Ireland or has no zone yet; otherwise the IANA id. */
export function registrationZoneLabel(
  timeZone: string | null | undefined
): string {
  if (!timeZone || timeZone === IRISH_TIME_ZONE) {
    return details.timeZoneNote
  }
  return timeZone
}

function shownAt(iso: string, timeZone: string | null | undefined): string {
  return `${formatInTimeZone(iso, timeZone)} (${registrationZoneLabel(timeZone)}).`
}

/** One sentence telling a visitor whether they can sign up, and when. */
export function registrationMessage(competition: RegistrationFacts): string {
  if (competition.status === 'CANCELLED') {
    return registration.cancelled
  }
  if (competition.status === 'FINISHED') {
    return registration.finished
  }
  switch (competition.registrationState) {
    case 'NOT_OPEN':
      return `${registration.opensOnPrefix} ${shownAt(competition.registrationOpensAt, competition.timeZone)}`
    case 'OPEN':
      return `${registration.openUntilPrefix} ${shownAt(competition.registrationClosesAt, competition.timeZone)}`
    case 'FULL':
      return registration.full
    case 'CLOSED':
      return registration.closed
  }
}

export interface DivisionGroup {
  key: string
  label: string
  divisions: DivisionDto[]
}

function compareWeightClass(a: string, b: string): number {
  return a.localeCompare(b, 'en', { numeric: true })
}

/** Divisions as the page lists them: a group per discipline and gender, each in a stable order. */
export function groupDivisions(
  divisions: readonly DivisionDto[]
): DivisionGroup[] {
  const groups: DivisionGroup[] = []
  for (const discipline of DISCIPLINES) {
    for (const gender of GENDERS) {
      const members = divisions
        .filter(
          division =>
            division.discipline === discipline && division.gender === gender
        )
        .sort(
          (a, b) =>
            AGE_CATEGORIES.indexOf(a.ageCategory) -
              AGE_CATEGORIES.indexOf(b.ageCategory) ||
            BELTS.indexOf(a.belt) - BELTS.indexOf(b.belt) ||
            compareWeightClass(a.weightClass, b.weightClass)
        )
      if (members.length > 0) {
        groups.push({
          key: `${discipline}-${gender}`,
          label: `${disciplines[discipline]} · ${genders[gender]}`,
          divisions: members,
        })
      }
    }
  }
  return groups
}
