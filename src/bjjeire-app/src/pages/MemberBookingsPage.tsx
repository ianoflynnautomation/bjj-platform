import type { JSX } from 'react'
import PageLayout from '@/components/layout/page-layout'
import { uiContent } from '@/config/ui-content'
import { AccountSignInGate } from '@/features/account/components/account-sign-in-gate'
import { AccountTabs } from '@/features/account/components/account-tabs'
import { MemberBookingsPanel } from '@/features/booking/components/member-bookings-panel'
import { MemberAppFrame } from '@/features/member-app/components/member-app-frame'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

const copy = uiContent.booking.mine

/** `/m/bookings` (Booking): book classes, join a waitlist, cancel, book private lessons (#9240 to #9243). */
export default function MemberBookingsPage(): JSX.Element {
  useDocumentTitle(copy.documentTitle)
  return (
    <PageLayout>
      <MemberAppFrame>
        <div className="space-y-6">
          <header className="space-y-2">
            <h1 className="display-expanded text-3xl font-bold text-fg">
              {copy.heading}
            </h1>
            <p className="text-sm text-fg-subtle">{copy.intro}</p>
          </header>
          <AccountSignInGate>
            <AccountTabs />
            <MemberBookingsPanel />
          </AccountSignInGate>
        </div>
      </MemberAppFrame>
    </PageLayout>
  )
}
