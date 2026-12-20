import type { JSX } from 'react'
import PageLayout from '@/components/layout/page-layout'
import { uiContent } from '@/config/ui-content'
import { AccountSignInGate } from '@/features/account/components/account-sign-in-gate'
import { MemberAppFrame } from '@/features/member-app/components/member-app-frame'
import { MemberMembershipPanel } from '@/features/member-app/components/member-membership-panel'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

const copy = uiContent.memberApp.membership

/** `/m/membership` (Gym): the signed-in member's plan (#9270). */
export default function MemberMembershipPage(): JSX.Element {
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
            <MemberMembershipPanel />
          </AccountSignInGate>
        </div>
      </MemberAppFrame>
    </PageLayout>
  )
}
