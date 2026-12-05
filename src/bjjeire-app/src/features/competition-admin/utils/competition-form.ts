import { uiContent } from '@/config/ui-content'
import type {
  DivisionDto,
  CompetitionCommand,
  CompetitionDto,
  CompetitionVenueDto,
} from '@/types/competitions'
import { IRISH_TIME_ZONE } from '@/features/organisation/utils/hosting-location'
import {
  dublinLocalToIso,
  endOfDublinDayIso,
  endOfZonedDayIso,
  isoToDublinLocal,
  isoToLocal,
  localToIso,
} from '@/utils/dublin-time'

const { validation } = uiContent.competitionAdmin

/** Every field as the input holds it. Conversion happens in `toCommand`. */
export interface CompetitionFormValues {
  name: string
  slug: string
  description: string
  date: string
  venueName: string
  venueAddress: string
  /** Euro, as typed: `25` or `25.50`. */
  entryFee: string
  /** The hosting location. Empty until one is chosen, or the only open one is used. */
  locationId: string
  /** `datetime-local` values read on the hosting location's clock. */
  opensAt: string
  closesAt: string
  competitorLimit: string
}

export type CompetitionFormErrors = Partial<
  Record<keyof CompetitionFormValues, string>
>

const SLUG = /^[a-z0-9]+(?:-[a-z0-9]+)*$/u
const EURO = /^\d+(?:\.\d{1,2})?$/u
const WHOLE = /^\d+$/u
const RESERVED_SLUG = 'admin'
const MAX_NAME = 120
const MAX_DESCRIPTION = 4000
// The API's venue limits (VenueValidator).
const MAX_VENUE = 100
const MAX_ADDRESS = 200

export function emptyCompetitionForm(): CompetitionFormValues {
  return {
    name: '',
    slug: '',
    description: '',
    date: '',
    venueName: '',
    venueAddress: '',
    entryFee: '',
    locationId: '',
    opensAt: '',
    closesAt: '',
    competitorLimit: '',
  }
}

function zoneOf(timeZone: string | undefined): string {
  return timeZone && timeZone !== '' ? timeZone : IRISH_TIME_ZONE
}

function clockToIso(local: string, timeZone: string): string | null {
  return timeZone === IRISH_TIME_ZONE
    ? dublinLocalToIso(local)
    : localToIso(local, timeZone)
}

function clockFromIso(iso: string, timeZone: string): string {
  return timeZone === IRISH_TIME_ZONE
    ? isoToDublinLocal(iso)
    : isoToLocal(iso, timeZone)
}

function endOfDay(day: string, timeZone: string): string | null {
  return timeZone === IRISH_TIME_ZONE
    ? endOfDublinDayIso(day)
    : endOfZonedDayIso(day, timeZone)
}

export function toFormValues(
  competition: CompetitionDto
): CompetitionFormValues {
  return {
    name: competition.name,
    slug: competition.slug,
    description: competition.description ?? '',
    date: competition.date,
    venueName: competition.venue?.venue ?? '',
    venueAddress: competition.venue?.address ?? '',
    entryFee: (competition.entryFeeCents / 100).toFixed(2),
    locationId: competition.locationId ?? '',
    opensAt: clockFromIso(
      competition.registrationOpensAt,
      zoneOf(competition.timeZone)
    ),
    closesAt: clockFromIso(
      competition.registrationClosesAt,
      zoneOf(competition.timeZone)
    ),
    competitorLimit:
      competition.competitorLimit === null ||
      competition.competitorLimit === undefined
        ? ''
        : String(competition.competitorLimit),
  }
}

/** Whole cents from typed euro, without floating-point arithmetic. Null when it is not an amount. */
export function parseEuroToCents(text: string): number | null {
  const trimmed = text.trim()
  if (!EURO.test(trimmed)) {
    return null
  }
  const [euro, cents = ''] = trimmed.split('.')
  return Number(euro) * 100 + Number(cents.padEnd(2, '0'))
}

function slugError(slug: string): string | undefined {
  if (slug === '') {
    return validation.slugRequired
  }
  if (slug === RESERVED_SLUG) {
    return validation.slugReserved
  }
  return SLUG.test(slug) ? undefined : validation.slugInvalid
}

function closesAtError(
  values: CompetitionFormValues,
  timeZone: string
): string | undefined {
  const closes = clockToIso(values.closesAt, timeZone)
  if (closes === null) {
    return validation.closesAtRequired
  }
  const opens = clockToIso(values.opensAt, timeZone)
  if (opens !== null && closes <= opens) {
    return validation.windowOrder
  }
  const dayEnd = endOfDay(values.date, timeZone)
  if (dayEnd !== null && closes > dayEnd) {
    return validation.windowAfterDay
  }
  return undefined
}

/** The same rules the API applies on save and on publish, so the organiser hears about them before sending. */
export function validateCompetitionForm(
  values: CompetitionFormValues,
  timeZone: string = IRISH_TIME_ZONE
): CompetitionFormErrors {
  const name = values.name.trim()
  const limit = values.competitorLimit.trim()
  const candidates: CompetitionFormErrors = {
    name:
      name === ''
        ? validation.nameRequired
        : name.length > MAX_NAME
          ? validation.nameTooLong
          : undefined,
    slug: slugError(values.slug.trim()),
    description:
      values.description.length > MAX_DESCRIPTION
        ? validation.descriptionTooLong
        : undefined,
    date: values.date === '' ? validation.dateRequired : undefined,
    venueName:
      values.venueName.trim() === ''
        ? validation.venueNameRequired
        : values.venueName.trim().length > MAX_VENUE
          ? validation.venueNameTooLong
          : undefined,
    venueAddress:
      values.venueAddress.trim().length > MAX_ADDRESS
        ? validation.venueAddressTooLong
        : undefined,
    entryFee:
      parseEuroToCents(values.entryFee) === null
        ? validation.feeInvalid
        : undefined,
    locationId:
      values.locationId.trim() === '' ? validation.locationRequired : undefined,
    opensAt:
      clockToIso(values.opensAt, timeZone) === null
        ? validation.opensAtRequired
        : undefined,
    closesAt: closesAtError(values, timeZone),
    competitorLimit:
      limit !== '' && (!WHOLE.test(limit) || Number(limit) < 1)
        ? validation.limitInvalid
        : undefined,
  }
  const found: CompetitionFormErrors = {}
  for (const [field, message] of Object.entries(candidates) as [
    keyof CompetitionFormValues,
    string | undefined,
  ][]) {
    if (message !== undefined) {
      found[field] = message
    }
  }
  return found
}

/**
 * Builds the request body from values that passed validation.
 *
 * @param existingVenue the stored venue, so map coordinates the form does not edit are not lost
 */
export function toCommand(
  values: CompetitionFormValues,
  divisions: readonly DivisionDto[],
  existingVenue?: CompetitionVenueDto | null,
  timeZone: string = IRISH_TIME_ZONE
): CompetitionCommand {
  const description = values.description.trim()
  const limit = values.competitorLimit.trim()
  return {
    slug: values.slug.trim(),
    locationId: values.locationId.trim(),
    name: values.name.trim(),
    description: description === '' ? null : description,
    date: values.date,
    venue: {
      venue: values.venueName.trim(),
      address: values.venueAddress.trim(),
      ...(existingVenue?.coordinates
        ? { coordinates: existingVenue.coordinates }
        : {}),
    },
    entryFeeCents: parseEuroToCents(values.entryFee) ?? 0,
    registrationOpensAt: clockToIso(values.opensAt, timeZone) ?? '',
    registrationClosesAt: clockToIso(values.closesAt, timeZone) ?? '',
    competitorLimit: limit === '' ? null : Number(limit),
    divisions: [...divisions],
  }
}
