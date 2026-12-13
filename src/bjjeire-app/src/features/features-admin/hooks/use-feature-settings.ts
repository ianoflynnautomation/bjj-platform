import { useQuery, type UseQueryResult } from '@tanstack/react-query'
import type { FeatureSettingView } from '@/types/features'
import { getFeatureSettings } from '../api/feature-admin-api'
import { FEATURE_SETTINGS_KEY } from '../api/query-keys'

/** The features page list. It runs only after the owner is signed in. */
export function useFeatureSettings(): UseQueryResult<FeatureSettingView[]> {
  return useQuery({
    queryKey: FEATURE_SETTINGS_KEY,
    queryFn: getFeatureSettings,
    retry: false,
  })
}
