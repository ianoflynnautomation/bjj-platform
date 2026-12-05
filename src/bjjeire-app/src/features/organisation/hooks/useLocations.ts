import { useQuery, type UseQueryResult } from '@tanstack/react-query'
import type { PaginatedResponse } from '@/types/common'
import type { LocationDto } from '@/types/organisation'
import { getLocations } from '../api/organisation-api'
import { LOCATIONS_KEY } from '../api/query-keys'

/** The organisation's locations, for the locations page and the hosting-location fields. */
export function useLocations(): UseQueryResult<PaginatedResponse<LocationDto>> {
  return useQuery({
    queryKey: LOCATIONS_KEY,
    queryFn: getLocations,
    retry: false,
  })
}
