import type { PaginatedResponse } from '@/types/common'
import { BOOTSTRAP_LOCATION_ID, type LocationDto } from '@/types/organisation'

export function createLocation(
  overrides: Partial<LocationDto> = {}
): LocationDto {
  return {
    id: BOOTSTRAP_LOCATION_ID,
    name: 'BJJ Éire',
    address: {
      street: '1 Quay Street',
      postcode: 'D01',
      city: 'Dublin',
      region: 'Dublin',
      country: 'IE',
    },
    coordinates: null,
    timeZone: 'Europe/Dublin',
    currency: 'EUR',
    state: 'OPEN',
    closedAt: null,
    version: 0,
    ...overrides,
  }
}

export function createPaginatedLocations(
  locations: LocationDto[]
): PaginatedResponse<LocationDto> {
  return {
    data: locations,
    pagination: {
      totalItems: locations.length,
      currentPage: 1,
      pageSize: 100,
      totalPages: locations.length === 0 ? 0 : 1,
      hasNextPage: false,
      hasPreviousPage: false,
      nextPageUrl: null,
      previousPageUrl: null,
    },
  }
}
