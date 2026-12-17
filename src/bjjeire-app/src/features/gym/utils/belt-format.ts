import { isAxiosError } from 'axios'
import { uiContent } from '@/config/ui-content'
import type { ReadinessCheck, StepDto } from '@/types/belts'

const { rank } = uiContent.gym

const DATE = new Intl.DateTimeFormat('en-IE', {
  dateStyle: 'medium',
  timeZone: 'UTC',
})

/** "Blue, 1 stripe", or just "Blue" with no stripes. */
export function stepLabel(step: Pick<StepDto, 'rankName' | 'stripes'>): string {
  return rank.step(step.rankName, step.stripes)
}

/** One requirement and how the member stands, such as "12 of 30 classes". */
export function checkLabel(check: ReadinessCheck): string {
  switch (check.requirement) {
    case 'minClasses':
      return rank.check.minClasses(check.actual, check.required)
    case 'minWeeksAtRank':
      return rank.check.minWeeksAtRank(check.actual, check.required)
    case 'minAge':
      return rank.check.minAge(check.actual, check.required)
    case 'curriculum':
      return rank.check.curriculum(check.name ?? check.curriculumItemId ?? '')
  }
}

/** A date the API sends as `YYYY-MM-DD`, shown as "31 May 2026". */
export function formatDay(day: string): string {
  return DATE.format(new Date(`${day}T00:00:00Z`))
}

/** Today as `YYYY-MM-DD` in the browser's zone, for a date field. */
export function todayIso(): string {
  const now = new Date()
  const month = String(now.getMonth() + 1).padStart(2, '0')
  const day = String(now.getDate()).padStart(2, '0')
  return `${now.getFullYear()}-${month}-${day}`
}

/** Whether the API refused because the promotion is already recorded (#9232). */
export function isPromotionExists(error: unknown): boolean {
  if (!isAxiosError(error)) {
    return false
  }
  const type: unknown = (error.response?.data as { type?: unknown } | undefined)
    ?.type
  return type === 'urn:bjjeire:promotion-exists'
}
