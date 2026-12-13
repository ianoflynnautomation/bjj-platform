import { useQuery } from '@tanstack/react-query'
import type { FeatureFlagName } from '../definitions'
import { featureAtLocation } from '../feature-at-location'
import { featureLocationsQueryOptions } from '../query-options'
import { useFeatureFlag } from './use-feature-flag'

/**
 * Whether `flag` is on at `locationId`. Without a location, this is the flat
 * switch (on at any location). Competitions and Merch ignore the location.
 */
export function useFeatureAtLocation(
  flag: FeatureFlagName,
  locationId?: string
): boolean {
  const flat = useFeatureFlag(flag)
  const located =
    flag !== 'Competitions' &&
    flag !== 'Merch' &&
    locationId !== undefined &&
    locationId !== ''
  const locations = useQuery({
    ...featureLocationsQueryOptions(),
    enabled: located,
  })
  return featureAtLocation(flag, locationId, flat, locations.data)
}
