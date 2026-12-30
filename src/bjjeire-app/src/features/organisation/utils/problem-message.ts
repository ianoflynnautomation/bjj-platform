import { isAxiosError } from 'axios'
import { uiContent } from '@/config/ui-content'
import type { LocationFormErrors } from './location-form'

const { errors, validation } = uiContent.organisation

/** The API's own explanation of a refused write, which is written for the organiser to act on. */
export function problemMessage(error: unknown): string {
  if (!isAxiosError(error)) {
    return errors.generic
  }
  if (error.response?.status === 401) {
    return errors.signedOut
  }
  const detail: unknown = (
    error.response?.data as { detail?: unknown } | undefined
  )?.detail
  return typeof detail === 'string' && detail !== '' ? detail : errors.generic
}

/** What to enter instead, by the field name the API refused. */
const LOCATION_FIELDS: Record<string, LocationFormErrors> = {
  Name: { name: validation.nameRequired },
  'Address.Street': { street: validation.streetRequired },
  'Address.Postcode': { postcode: validation.postcodeRequired },
  'Address.City': { city: validation.cityRequired },
  'Address.Region': { region: validation.regionTooLong },
  'Address.Country': { country: validation.countryUnknown },
  TimeZone: { timeZone: validation.timeZoneUnknown },
  Currency: { currency: validation.currencyUnsupported },
}

/** The location form's fields a 400 names; empty when it names none the form can point at (#9110). */
export function locationFieldErrors(error: unknown): LocationFormErrors {
  if (!isAxiosError(error) || error.response?.status !== 400) {
    return {}
  }
  const refused: unknown = (
    error.response.data as { errors?: unknown } | undefined
  )?.errors
  if (!Array.isArray(refused)) {
    return {}
  }
  return Object.assign(
    {},
    ...refused.map(
      (item: { field?: string } | null) =>
        LOCATION_FIELDS[item?.field ?? ''] ?? {}
    )
  ) as LocationFormErrors
}
