import type { JSX } from 'react'
import PageLayout from '@/components/layout/page-layout'
import { uiContent } from '@/config/ui-content'
import { GymTestIds } from '@/constants/gymDataTestIds'
import { AccountSignInGate } from '@/features/account/components/account-sign-in-gate'
import { useFeatureFlag } from '@/features/feature-flags'
import { MemberSettingsPanel } from '@/features/gym/components/member-settings-panel'
import { MemberAppFrame } from '@/features/member-app/components/member-app-frame'
import { NotificationSettings } from '@/features/member-app/components/notification-settings'
import { OrganisationSwitcher } from '@/features/member-app/components/organisation-switcher'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

const copy = uiContent.gym.settings

/** `/m/settings`: notifications while Member app is on, the insights opt-out while Member insights is on. */
export default function MemberSettingsPage(): JSX.Element {
  useDocumentTitle(copy.documentTitle)
  const notifications = useFeatureFlag('MemberApp')
  const insights = useFeatureFlag('MemberInsights')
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
            {notifications ? <NotificationSettings /> : null}
            {notifications ? <OrganisationSwitcher /> : null}
            {insights ? (
              <MemberSettingsPanel dataTestId={GymTestIds.SETTINGS} />
            ) : null}
          </AccountSignInGate>
        </div>
      </MemberAppFrame>
    </PageLayout>
  )
}
