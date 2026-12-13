import { API_RESOURCE_ROUTES } from '@/config/api-routes'
import { api } from '@/lib/api-client'
import type {
  ApplyPresetCommand,
  FeatureSettingView,
  PresetResult,
  UpdateFeatureCommand,
} from '@/types/features'

const admin = API_RESOURCE_ROUTES.featureAdmin

/** Every Gym and Insights row for the features page (#9200). */
export function getFeatureSettings(): Promise<FeatureSettingView[]> {
  return api.get(admin)
}

/** One owner switch. Members and Timetable are refused: send Gym instead. */
export function updateFeature(
  feature: string,
  command: UpdateFeatureCommand
): Promise<FeatureSettingView> {
  return api.put(`${admin}/${encodeURIComponent(feature)}`, command)
}

/** Essentials or Complete. A dry run writes nothing (#9201). */
export function applyPreset(
  command: ApplyPresetCommand
): Promise<PresetResult> {
  return api.post(`${admin}/preset`, command)
}
