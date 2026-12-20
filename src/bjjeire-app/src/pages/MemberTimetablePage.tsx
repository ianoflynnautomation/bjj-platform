import type { JSX } from 'react'
import PageLayout from '@/components/layout/page-layout'
import { uiContent } from '@/config/ui-content'
import { AccountSignInGate } from '@/features/account/components/account-sign-in-gate'
import { MemberAppFrame } from '@/features/member-app/components/member-app-frame'
import { MemberTimetablePanel } from '@/features/member-app/components/member-timetable-panel'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

const copy = uiContent.memberApp.timetable

/** `/m/timetable` (Gym): classes at the member's locations (#9270). */
export default function MemberTimetablePage(): JSX.Element {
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
            <MemberTimetablePanel />
          </AccountSignInGate>
        </div>
      </MemberAppFrame>
    </PageLayout>
  )
}
