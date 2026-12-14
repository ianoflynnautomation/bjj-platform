import type { JSX } from 'react'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { uiContent } from '@/config/ui-content'
import { GymTestIds } from '@/constants/gymDataTestIds'
import { usePlans } from '../hooks/useGymAdmin'

const copy = uiContent.gym.plans

export const PlansPanel = function PlansPanel(): JSX.Element {
  const plans = usePlans()
  const rows = plans.data?.data ?? []

  return (
    <section className="space-y-8" data-testid={GymTestIds.PLANS}>
      <header className="space-y-2">
        <h1 className="text-2xl font-bold text-fg">{copy.heading}</h1>
        <p className="text-sm text-fg-subtle">{copy.intro}</p>
      </header>
      {plans.isPending && <LoadingState message={copy.heading} />}
      {plans.isError && (
        <ErrorState
          message={copy.loadFailed}
          onRetry={() => void plans.refetch()}
        />
      )}
      {plans.isSuccess && rows.length === 0 && (
        <p className="text-sm text-fg-muted">{copy.empty}</p>
      )}
      {plans.isSuccess && rows.length > 0 && (
        <ul aria-label={copy.listLabel} className="space-y-2">
          {rows.map(plan => (
            <li
              key={plan.id}
              data-testid={GymTestIds.PLAN_ROW}
              className="text-sm text-fg"
            >
              {plan.name}
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}
