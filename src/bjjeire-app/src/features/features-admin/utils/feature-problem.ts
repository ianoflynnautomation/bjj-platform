import { isAxiosError } from 'axios'
import type { FeatureScope } from '@/types/features'

export const FEATURE_NEEDS = 'urn:bjjeire:feature-needs'
export const FEATURE_OFF_IMPACT = 'urn:bjjeire:feature-off-impact'

export interface SwitchRequest {
  feature: string
  scope: FeatureScope
  locationIds: string[]
  version: number
}

export interface FeatureProblem {
  type?: string
  detail: string
  missing: string[]
  impact: string[]
}

export type SwitchFollowUp =
  | { kind: 'needs'; request: SwitchRequest; missing: string[] }
  | { kind: 'impact'; request: SwitchRequest; impact: string[] }
  | { kind: 'message'; message: string }

/** The problem document on a refused feature switch. */
export function readFeatureProblem(error: unknown): FeatureProblem {
  if (!isAxiosError(error)) {
    return { detail: '', missing: [], impact: [] }
  }
  const data = error.response?.data as
    | {
        type?: unknown
        detail?: unknown
        missing?: unknown
        impact?: unknown
      }
    | undefined
  return {
    type: typeof data?.type === 'string' ? data.type : undefined,
    detail: typeof data?.detail === 'string' ? data.detail : '',
    missing: stringList(data?.missing),
    impact: stringList(data?.impact),
  }
}

/** What the page should show after a refused switch. */
export function interpretSwitchError(
  error: unknown,
  request: SwitchRequest,
  fallback: string
): SwitchFollowUp {
  const problem = readFeatureProblem(error)
  if (problem.type === FEATURE_NEEDS && problem.missing.length > 0) {
    return { kind: 'needs', request, missing: problem.missing }
  }
  if (problem.type === FEATURE_OFF_IMPACT && problem.impact.length > 0) {
    return { kind: 'impact', request, impact: problem.impact }
  }
  return { kind: 'message', message: problem.detail || fallback }
}

function stringList(value: unknown): string[] {
  if (!Array.isArray(value)) {
    return []
  }
  return value.filter((item): item is string => typeof item === 'string')
}
