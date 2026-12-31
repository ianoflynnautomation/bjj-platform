import type { JSX } from 'react'
import { Link } from 'react-router'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { GymTestIds } from '@/constants/gymDataTestIds'
import { MemberAttendance } from '@/features/attendance/components/member-attendance'
import { BillingHistoryPanel } from '@/features/billing/components/billing-history-panel'
import { useFeatureFlag } from '@/features/feature-flags'
import { useStaff } from '@/features/staff/hooks/useStaff'
import { mayUse } from '@/features/staff/utils/staff-access'
import { useBillingOff, useMember, useMemberships } from '../hooks/useGymAdmin'
import { MemberBelts } from './member-belts'
import { PaymentForm } from './payment-form'

const copy = uiContent.gym.member

interface MemberPanelProps {
  memberId: string
}

export const MemberPanel = function MemberPanel({
  memberId,
}: MemberPanelProps): JSX.Element {
  const member = useMember(memberId)
  const memberships = useMemberships(memberId)
  const staff = useStaff()
  const beltTracking = useFeatureFlag('BeltTracking')
  const billing = useFeatureFlag('Billing')
  const attendance = useFeatureFlag('Attendance')
  const membership = memberships.data?.data[0]
  const billingOff = useBillingOff(membership?.soldAtLocationId)
  const showPayment =
    membership !== undefined && mayUse(staff, 'paymentRecord') && billingOff

  if (member.isPending) {
    return <LoadingState message={copy.documentTitle} />
  }
  if (member.isError || member.data === undefined) {
    return (
      <ErrorState
        message={copy.loadFailed}
        onRetry={() => void member.refetch()}
      />
    )
  }

  return (
    <section className="space-y-8" data-testid={GymTestIds.MEMBER}>
      <header className="space-y-2">
        <Link
          to={paths.adminMembers.getHref()}
          className="text-sm font-semibold text-fg-muted underline-offset-2 hover:underline"
        >
          {copy.back}
        </Link>
        <h1 className="text-2xl font-bold text-fg">{member.data.name}</h1>
        <p className="text-sm text-fg-subtle">
          {copy.stateLabel}: {member.data.state}
        </p>
      </header>
      {showPayment && membership !== undefined && (
        <PaymentForm memberId={memberId} membershipId={membership.id} />
      )}
      {billing && mayUse(staff, 'moneyFigures') && (
        <BillingHistoryPanel
          memberId={memberId}
          mayRefund={mayUse(staff, 'refunds')}
        />
      )}
      {attendance && mayUse(staff, 'attendance') && (
        <MemberAttendance memberId={memberId} />
      )}
      {beltTracking && <MemberBelts memberId={memberId} />}
    </section>
  )
}
