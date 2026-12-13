import { http, HttpResponse } from 'msw'
import { API_ROUTES } from '@/config/api-routes'
import { DEFAULT_FLAGS, type FeatureFlagsMap } from '@/features/feature-flags'

export const defaultFeatureFlags: FeatureFlagsMap = {
  ...DEFAULT_FLAGS,
}

export const featureFlagsHandlers = [
  http.get(`*${API_ROUTES.featureFlags}`, () =>
    HttpResponse.json(defaultFeatureFlags)
  ),
]
