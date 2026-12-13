import type { FeatureFlagName } from './definitions'
import type { FeatureLocationMap } from '@/types/features'

/**
 * Whether a flag is on at one location. Competitions and Merch are deployment
 * flags, so they follow the flat switch. An organisation flag with no location
 * is on when it is on anywhere. A missing location fails closed.
 */
export function featureAtLocation(
  flag: FeatureFlagName,
  locationId: string | undefined,
  flat: boolean,
  locations: FeatureLocationMap | undefined
): boolean {
  if (flag === 'Competitions' || flag === 'Merch') {
    return flat
  }
  if (locationId === undefined || locationId === '') {
    return flat
  }
  return locations?.[locationId]?.[flag] === true
}
