import type { JSX } from 'react'
import { isAxiosError } from 'axios'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { uiContent } from '@/config/ui-content'
import { GymTestIds } from '@/constants/gymDataTestIds'
import { useMyMemberships, usePublicPlans } from '../hooks/use-member-app'

const copy = uiContent.memberApp.membership

function stateLabel(state: string): string {
  if (state === 'active') {
    return copy.states.active
  }
  if (state === 'frozen') {
    return copy.states.frozen
  }
  if (state === 'cancelled') {
    return copy.states.cancelled
  }
  if (state === 'ended') {
    return copy.states.ended
  }
  return copy.unknownState
}

function dayLabel(value: string | undefined): string {
  if (!value) {
    return ''
  }
  const match = /^(\d{4})-(\d{2})-(\d{2})/u.exec(value)
  if (!match) {
    return value
  }
  return `${match[3]}/${match[2]}/${match[1]}`
}

/** The signed-in member's plans (#9270). */
export const MemberMembershipPanel =
  function MemberMembershipPanel(): JSX.Element {
    const memberships = useMyMemberships()
    const plans = usePublicPlans()

    if (memberships.isPending || plans.isPending) {
      return <LoadingState />
    }
    if (memberships.isError) {
      if (
        isAxiosError(memberships.error) &&
        memberships.error.response?.status === 404
      ) {
        return <p className="text-sm text-fg">{copy.notMember}</p>
      }
      return (
        <ErrorState
          message={copy.loadFailed}
          onRetry={() => void memberships.refetch()}
        />
      )
    }
    if (plans.isError) {
      return (
        <ErrorState
          message={copy.loadFailed}
          onRetry={() => void plans.refetch()}
        />
      )
    }
    if (memberships.data.length === 0) {
      return <p className="text-sm text-fg-muted">{copy.empty}</p>
    }
    const names = new Map(plans.data.map(plan => [plan.id, plan.name]))
    return (
      <ul aria-label={copy.heading} className="space-y-3">
        {memberships.data.map(membership => (
          <li
            key={membership.id}
            className="space-y-1 rounded-lg bg-surface-solid p-4 ring-1 ring-hairline"
            data-testid={GymTestIds.MEMBER_APP_MEMBERSHIP}
          >
            <p className="font-semibold text-fg">
              {names.get(membership.planId) ?? copy.planUnknown}
            </p>
            <p className="text-sm text-fg-subtle">
              {stateLabel(membership.state)}
            </p>
            {membership.nextBillingOn ? (
              <p className="text-sm text-fg-muted">
                {copy.nextBilling} {dayLabel(membership.nextBillingOn)}
              </p>
            ) : null}
          </li>
        ))}
      </ul>
    )
  }
