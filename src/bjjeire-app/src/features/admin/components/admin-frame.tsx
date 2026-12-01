import { useState, type JSX, type ReactNode } from 'react'
import PageLayout from '@/components/layout/page-layout'
import { Button } from '@/components/ui/button/button'
import { uiContent } from '@/config/ui-content'
import { AdminTestIds } from '@/constants/adminDataTestIds'
import { logger } from '@/lib/logger'
import { useAdminSession } from '../hooks/useAdminSession'
import { AdminSignInGate } from './admin-sign-in-gate'
import { AdminTabs } from './admin-tabs'

const copy = uiContent.admin

const SignOutButton = function SignOutButton(): JSX.Element {
  const { signOut } = useAdminSession()
  const [signingOut, setSigningOut] = useState(false)
  const [failed, setFailed] = useState(false)

  async function handleSignOut(): Promise<void> {
    setSigningOut(true)
    setFailed(false)
    try {
      await signOut()
    } catch (error) {
      logger.warn('Organiser sign-out did not complete', error)
      setFailed(true)
    }
    // Signed out: this button is gone. Still signed in: it can be pressed again.
    setSigningOut(false)
  }

  return (
    <div className="flex items-center gap-3">
      {failed && (
        <p
          role="alert"
          className="text-sm text-danger-600 dark:text-danger-400"
        >
          {copy.signOutFailed}
        </p>
      )}
      <Button
        variant="outline"
        size="sm"
        onClick={() => void handleSignOut()}
        disabled={signingOut}
        data-testid={AdminTestIds.SIGN_OUT}
      >
        {signingOut ? copy.signingOut : copy.signOut}
      </Button>
    </div>
  )
}

interface AdminFrameProps {
  children: ReactNode
  /** What the organiser signs in to do; the admin area's wording by default. */
  signInMessage?: string
}

/**
 * The frame round every admin page (#8001, #8004): one organiser sign-in, the
 * tab bar and sign-out. The page inside keeps its own layout.
 */
export const AdminFrame = function AdminFrame({
  children,
  signInMessage = copy.signInMessage,
}: AdminFrameProps): JSX.Element {
  return (
    <PageLayout>
      <AdminSignInGate message={signInMessage}>
        <div className="space-y-8" data-testid={AdminTestIds.ROOT}>
          <div className="flex flex-wrap items-center justify-between gap-3 border-b border-hairline pb-2">
            <AdminTabs />
            <SignOutButton />
          </div>
          {children}
        </div>
      </AdminSignInGate>
    </PageLayout>
  )
}
