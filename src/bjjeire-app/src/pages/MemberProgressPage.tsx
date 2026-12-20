import type { JSX } from 'react'
import PageLayout from '@/components/layout/page-layout'
import { uiContent } from '@/config/ui-content'
import { AccountSignInGate } from '@/features/account/components/account-sign-in-gate'
import { ProgressPanel } from '@/features/gym/components/progress-panel'
import { MemberAppFrame } from '@/features/member-app/components/member-app-frame'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

const copy = uiContent.gym.progress

/** `/m/progress` (BeltTracking): the signed-in member's rank, history and next step (#9233). */
export default function MemberProgressPage(): JSX.Element {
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
            <ProgressPanel />
          </AccountSignInGate>
        </div>
      </MemberAppFrame>
    </PageLayout>
  )
}
