import type { JSX } from 'react'
import PageLayout from '@/components/layout/page-layout'
import { uiContent } from '@/config/ui-content'
import { GymTestIds } from '@/constants/gymDataTestIds'
import { AccountSignInGate } from '@/features/account/components/account-sign-in-gate'
import { MemberSettingsPanel } from '@/features/gym/components/member-settings-panel'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

const copy = uiContent.gym.settings

/** `/m/settings` (MemberInsights): the signed-in member's own choices, the member insights opt-out (#9324). */
export default function MemberSettingsPage(): JSX.Element {
  useDocumentTitle(copy.documentTitle)
  return (
    <PageLayout>
      <div className="space-y-6">
        <header className="space-y-2">
          <h1 className="display-expanded text-3xl font-bold text-fg">
            {copy.heading}
          </h1>
          <p className="text-sm text-fg-subtle">{copy.intro}</p>
        </header>
        <AccountSignInGate>
          <MemberSettingsPanel dataTestId={GymTestIds.SETTINGS} />
        </AccountSignInGate>
      </div>
    </PageLayout>
  )
}
