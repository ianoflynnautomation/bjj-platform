/** Owner scope for one Gym or Insights feature (spec 010, ADR-0032). */
export type FeatureScope = 'off' | 'allLocations' | 'chosenLocations'

/** One row of `GET /api/v1/feature/admin`. Members and Timetable follow Gym. */
export interface FeatureSettingView {
  feature: string
  descriptionKey: string
  entitled: boolean
  scope: FeatureScope
  locationIds: string[]
  agent: boolean
  needs: string[]
  follows?: string | null
  readOnlyUntil?: string | null
  version: number
}

/** `PUT /api/v1/feature/admin/{feature}`. */
export interface UpdateFeatureCommand {
  scope: FeatureScope
  locationIds?: string[]
  agent?: boolean | null
  version: number
  confirmImpact?: boolean
}

/** `POST /api/v1/feature/admin/preset`. */
export interface ApplyPresetCommand {
  preset: 'essentials' | 'complete'
  dryRun: boolean
  confirmImpact?: boolean
}

export interface FeatureChange {
  feature: string
  scope: FeatureScope
  locationIds: string[]
}

export interface FeatureImpact {
  feature: string
  impact: string[]
}

export interface PresetResult {
  dryRun: boolean
  changes: FeatureChange[]
  impacts: FeatureImpact[]
}

/** `GET /api/v1/featureflag/locations`: open locations, organisation flags only. */
export type FeatureLocationMap = Readonly<
  Record<string, Readonly<Partial<Record<string, boolean>>>>
>
