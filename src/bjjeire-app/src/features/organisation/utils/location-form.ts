import { uiContent } from '@/config/ui-content'
import type {
  CreateLocationCommand,
  LocationDto,
  UpdateLocationCommand,
} from '@/types/organisation'

const { validation } = uiContent.organisation

export interface LocationFormValues {
  name: string
  street: string
  postcode: string
  city: string
  region: string
  country: string
  timeZone: string
  currency: string
}

export type LocationFormErrors = Partial<
  Record<keyof LocationFormValues, string>
>

/** The API's limits (`LocationCommands`). */
const MAX = {
  name: 80,
  street: 120,
  postcode: 16,
  city: 80,
  region: 80,
} as const

function missingOrLong(value: string, max: number): boolean {
  const length = value.trim().length
  return length === 0 || length > max
}

const COUNTRY = /^[A-Za-z]{2}$/u
const CURRENCY = /^[A-Za-z]{3}$/u

export function emptyLocationForm(): LocationFormValues {
  return {
    name: '',
    street: '',
    postcode: '',
    city: '',
    region: '',
    country: '',
    timeZone: '',
    currency: '',
  }
}

export function locationFormFrom(location: LocationDto): LocationFormValues {
  return {
    name: location.name,
    street: location.address.street,
    postcode: location.address.postcode,
    city: location.address.city,
    region: location.address.region ?? '',
    country: location.address.country,
    timeZone: location.timeZone,
    currency: location.currency,
  }
}

export function validateLocationForm(
  values: LocationFormValues
): LocationFormErrors {
  const errors: LocationFormErrors = {}
  if (missingOrLong(values.name, MAX.name)) {
    errors.name = validation.nameRequired
  }
  if (missingOrLong(values.street, MAX.street)) {
    errors.street = validation.streetRequired
  }
  if (missingOrLong(values.postcode, MAX.postcode)) {
    errors.postcode = validation.postcodeRequired
  }
  if (missingOrLong(values.city, MAX.city)) {
    errors.city = validation.cityRequired
  }
  if (values.region.trim().length > MAX.region) {
    errors.region = validation.regionTooLong
  }
  if (!COUNTRY.test(values.country.trim())) {
    errors.country = validation.countryInvalid
  }
  if (values.timeZone.trim() === '') {
    errors.timeZone = validation.timeZoneRequired
  }
  if (!CURRENCY.test(values.currency.trim())) {
    errors.currency = validation.currencyInvalid
  }
  return errors
}

function command(values: LocationFormValues): CreateLocationCommand {
  const region = values.region.trim()
  return {
    name: values.name.trim(),
    address: {
      street: values.street.trim(),
      postcode: values.postcode.trim(),
      city: values.city.trim(),
      region: region === '' ? null : region,
      country: values.country.trim().toUpperCase(),
    },
    timeZone: values.timeZone.trim(),
    currency: values.currency.trim().toUpperCase(),
  }
}

export function toCreateLocationCommand(
  values: LocationFormValues
): CreateLocationCommand {
  return command(values)
}

export function toUpdateLocationCommand(
  values: LocationFormValues,
  version: number
): UpdateLocationCommand {
  return { ...command(values), version }
}
