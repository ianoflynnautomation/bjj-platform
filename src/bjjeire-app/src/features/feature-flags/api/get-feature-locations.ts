import { API_RESOURCE_ROUTES } from '@/config/api-routes'
import { api } from '@/lib/api-client'
import type { FeatureLocationMap } from '@/types/features'

/** Which organisation features are on at each open location (#9206). */
export function getFeatureLocations(): Promise<FeatureLocationMap> {
  return api.get(API_RESOURCE_ROUTES.featureFlagsLocations)
}
