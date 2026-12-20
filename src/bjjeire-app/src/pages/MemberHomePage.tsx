import type { JSX } from 'react'
import PageLayout from '@/components/layout/page-layout'
import { branding } from '@/config/branding'
import { uiContent } from '@/config/ui-content'
import { GymTestIds } from '@/constants/gymDataTestIds'
import { AccountSignInGate } from '@/features/account/components/account-sign-in-gate'
import { MemberAppFrame } from '@/features/member-app/components/member-app-frame'
import { MemberHomePanel } from '@/features/member-app/components/member-home-panel'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

const copy = uiContent.memberApp.home

/** `/m` (MemberApp): today, the next booking and the check-in code (#9270). */
export default function MemberHomePage(): JSX.Element {
  useDocumentTitle(copy.documentTitle)
  const brand = branding()
  return (
    <PageLayout>
      <MemberAppFrame>
        <div className="space-y-6" data-testid={GymTestIds.MEMBER_APP}>
          <header className="space-y-3">
            {brand.logoUrl ? (
              <img
                src={brand.logoUrl}
                alt={brand.organisationName}
                className="h-12 w-12 object-contain"
              />
            ) : null}
            <h1 className="display-expanded text-3xl font-bold text-fg">
              {brand.organisationName}
            </h1>
          </header>
          <AccountSignInGate>
            <MemberHomePanel />
          </AccountSignInGate>
        </div>
      </MemberAppFrame>
    </PageLayout>
  )
}
