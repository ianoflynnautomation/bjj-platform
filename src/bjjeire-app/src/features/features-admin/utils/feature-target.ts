import type { FeatureScope, FeatureSettingView } from '@/types/features'

const INSIGHTS = new Set([
  'Dashboard',
  'Reporting',
  'AttendanceAnalytics',
  'RevenueForecasting',
  'MemberInsights',
])

/** Insights features are on for the whole organisation or off. */
export function isInsightsFeature(feature: string): boolean {
  return INSIGHTS.has(feature)
}

/** Members and Timetable are rows. The stored switch is Gym. */
export function storedSwitch(row: FeatureSettingView): string {
  return row.follows === 'Gym' ? 'Gym' : row.feature
}

/**
 * The stored feature and version for a name the API reports as missing.
 * Timetable and Members both write Gym.
 */
export function switchVersion(
  rows: readonly FeatureSettingView[],
  name: string
): { feature: string; version: number } {
  if (name === 'Gym' || name === 'Members' || name === 'Timetable') {
    const members = rows.find(row => row.feature === 'Members')
    const gym = rows.find(row => row.feature === 'Gym')
    return { feature: 'Gym', version: members?.version ?? gym?.version ?? 0 }
  }
  const row = rows.find(item => item.feature === name)
  return { feature: name, version: row?.version ?? 0 }
}

export function isFeatureOn(scope: FeatureScope): boolean {
  return scope !== 'off'
}
