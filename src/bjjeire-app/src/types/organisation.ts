import type { GeoCoordinatesDto } from './common'

/** The location created for records that had none (spec 007, the data move). */
export const BOOTSTRAP_LOCATION_ID = 'bbbbbbbbbbbbbbbbbbbbbbbb'

export type LocationState = 'OPEN' | 'CLOSED'

export interface LocationAddress {
  street: string
  postcode: string
  city: string
  region?: string | null
  country: string
}

export interface LocationDto {
  id: string
  name: string
  address: LocationAddress
  coordinates?: GeoCoordinatesDto | null
  timeZone: string
  currency: string
  state: LocationState
  closedAt?: string | null
  version: number
}

export interface CreateLocationCommand {
  name: string
  address: LocationAddress
  timeZone: string
  currency: string
}

export interface UpdateLocationCommand extends CreateLocationCommand {
  version: number
}
