import type { PlanPriceDto, PublicPlanDto } from '@/types/billing'

/** The waiver text's version, recorded on each member who signs it. Change it when the copy changes. */
export const WAIVER_VERSION = '2026-12'

/**
 * Where a plan is joined: the location the gym's link names when the plan is sold there, otherwise the first
 * location the plan is priced at where Billing is on. Null when there is none.
 */
export function joinPrice(
  plan: PublicPlanDto,
  linkedLocationId: string | null,
  billingOn: (locationId: string) => boolean
): PlanPriceDto | null {
  const open = plan.prices.filter(price => billingOn(price.locationId))
  return (
    open.find(price => price.locationId === linkedLocationId) ?? open[0] ?? null
  )
}
