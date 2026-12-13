import { getFeatureLocations } from './api/get-feature-locations'
import { loadFeatureFlags } from './resolve'

/** How often a signed-in browser asks again (FR-008). The server cache is 30 seconds. */
export const FEATURE_FLAG_REFRESH_MS = 60_000

export const FEATURE_FLAGS_KEY = ['feature-flags'] as const

export const FEATURE_LOCATIONS_KEY = ['feature-flags', 'locations'] as const

/** Flat switches. Overrides the app-wide stale time and focus rule. */
export function featureFlagQueryOptions(): {
  queryKey: typeof FEATURE_FLAGS_KEY
  queryFn: typeof loadFeatureFlags
  refetchInterval: number
  refetchOnWindowFocus: true
  staleTime: 0
} {
  return {
    queryKey: FEATURE_FLAGS_KEY,
    queryFn: loadFeatureFlags,
    refetchInterval: FEATURE_FLAG_REFRESH_MS,
    refetchOnWindowFocus: true,
    staleTime: 0,
  }
}

/** Per-location switches. Same refresh as the flat list. */
export function featureLocationsQueryOptions(): {
  queryKey: typeof FEATURE_LOCATIONS_KEY
  queryFn: typeof getFeatureLocations
  refetchInterval: number
  refetchOnWindowFocus: true
  staleTime: 0
} {
  return {
    queryKey: FEATURE_LOCATIONS_KEY,
    queryFn: getFeatureLocations,
    refetchInterval: FEATURE_FLAG_REFRESH_MS,
    refetchOnWindowFocus: true,
    staleTime: 0,
  }
}
