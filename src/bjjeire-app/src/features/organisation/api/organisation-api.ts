import { API_RESOURCE_ROUTES } from '@/config/api-routes'
import { api } from '@/lib/api-client'
import type { PaginatedResponse } from '@/types/common'
import type {
  CreateLocationCommand,
  LocationDto,
  UpdateLocationCommand,
} from '@/types/organisation'

const locations = `${API_RESOURCE_ROUTES.organisationAdmin}/location`

/** Every location, open and closed. One page is the API maximum. */
export const getLocations = (): Promise<PaginatedResponse<LocationDto>> =>
  api.get(locations, { params: { page: 1, pageSize: 100 } })

export const createLocation = (
  command: CreateLocationCommand
): Promise<LocationDto> => api.post(locations, command)

export const updateLocation = (
  id: string,
  command: UpdateLocationCommand
): Promise<LocationDto> =>
  api.put(`${locations}/${encodeURIComponent(id)}`, command)

export const closeLocation = (
  id: string,
  version: number
): Promise<LocationDto> =>
  api.post(`${locations}/${encodeURIComponent(id)}/close`, { version })
