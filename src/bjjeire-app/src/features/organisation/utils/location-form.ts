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
  const name = values.name.trim()
  const errors: LocationFormErrors = {}
  if (name === '' || name.length > 80) {
    errors.name = validation.nameRequired
  }
  if (values.street.trim() === '') {
    errors.street = validation.streetRequired
  }
  if (values.postcode.trim() === '') {
    errors.postcode = validation.postcodeRequired
  }
  if (values.city.trim() === '') {
    errors.city = validation.cityRequired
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
