import { useEffect, useState, type JSX, type ReactNode } from 'react'
import { useQueryClient, type Query } from '@tanstack/react-query'
import { Button } from '@/components/ui/button/button'
import LoadingState from '@/components/ui/state/loading-state'
import { uiContent } from '@/config/ui-content'
import { BjjEireCompetitionAdminTestIds } from '@/constants/bjjEireCompetitionDataTestIds'
import { SHOP_SETTINGS_KEY } from '@/features/merch-admin/api/query-keys'
import {
  hasAdminSession,
  signInAdmin,
  signOutAdmin,
  usesLocalSignIn,
} from '@/lib/admin-auth'
import { logger } from '@/lib/logger'
import {
  AdminSessionContext,
  type AdminSession,
} from '../hooks/useAdminSession'

const { signIn } = uiContent.bjjEireCompetitionAdmin

type GateState = 'checking' | 'signedOut' | 'signingIn' | 'signedIn'

interface AdminSignInGateProps {
  children: ReactNode
  /** What the organiser signs in to do; the competitions wording by default. */
  message?: string
}

/** Every organiser read is cached under an `admin-` key, or is the shop's settings. */
function isAdminQuery(query: Query): boolean {
  const [name] = query.queryKey
  return (
    (typeof name === 'string' && name.startsWith('admin-')) ||
    name === SHOP_SETTINGS_KEY[0]
  )
}

/**
 * Shows the organiser screens only to someone signed in with the workforce
 * account. The API is what refuses everyone else (#5004, #8006); this keeps
 * the screens from loading data they cannot have. Only the organiser's own
 * session opens it: an account holder's sign-in is a different one (#8006).
 */
export const AdminSignInGate = function AdminSignInGate({
  children,
  message = signIn.message,
}: AdminSignInGateProps): JSX.Element {
  const queryClient = useQueryClient()
  const [state, setState] = useState<GateState>('checking')
  const [failed, setFailed] = useState(false)
  const [signOutIncomplete, setSignOutIncomplete] = useState(false)

  useEffect((): (() => void) => {
    let active = true
    hasAdminSession()
      .then(signedIn => {
        if (active) {
          setState(signedIn ? 'signedIn' : 'signedOut')
        }
      })
      .catch((error: unknown) => {
        logger.warn('Organiser sign-in check failed', error)
        if (active) {
          setState('signedOut')
        }
      })
    return () => {
      active = false
    }
  }, [])

  async function handleSignIn(): Promise<void> {
    setFailed(false)
    setSignOutIncomplete(false)
    setState('signingIn')
    try {
      const signedIn = await signInAdmin()
      setFailed(!signedIn)
      setState(signedIn ? 'signedIn' : 'signedOut')
    } catch (error) {
      logger.warn('Organiser sign-in did not complete', error)
      setFailed(true)
      setState('signedOut')
    }
  }

  const session: AdminSession = {
    signOut: async () => {
      let incomplete = false
      try {
        await signOutAdmin()
      } catch (error) {
        // MSAL has already forgotten the account; Entra may still hold the session.
        logger.warn('Microsoft sign-out did not complete', error)
        incomplete = true
      }
      const stillSignedIn = await hasAdminSession()
      if (stillSignedIn) {
        if (incomplete) {
          // Still signed in: nothing changed, so the sign-out button says it failed.
          throw new Error('Organiser sign-out did not complete')
        }
        return
      }
      queryClient.removeQueries({ predicate: isAdminQuery })
      setSignOutIncomplete(incomplete)
      setState('signedOut')
    },
  }

  if (state === 'checking') {
    return <LoadingState message={signIn.checking} />
  }
  if (state === 'signedIn') {
    return <AdminSessionContext value={session}>{children}</AdminSessionContext>
  }
  return (
    <section
      aria-labelledby="admin-sign-in-heading"
      className="mx-auto my-10 max-w-lg rounded-xl bg-surface-solid p-6 text-center shadow-card ring-1 ring-hairline"
      data-testid={BjjEireCompetitionAdminTestIds.SIGN_IN}
    >
      <h1 id="admin-sign-in-heading" className="text-lg font-bold text-fg">
        {signIn.heading}
      </h1>
      <p className="mt-1 text-sm text-fg-subtle">
        {usesLocalSignIn() ? signIn.localMessage : message}
      </p>
      {signOutIncomplete && (
        <p
          role="alert"
          className="mt-3 text-sm text-danger-600 dark:text-danger-400"
        >
          {uiContent.admin.signOutIncomplete}
        </p>
      )}
      {failed && (
        <p
          role="alert"
          className="mt-3 text-sm text-danger-600 dark:text-danger-400"
        >
          {signIn.failed}
        </p>
      )}
      <Button
        className="mt-6"
        onClick={() => void handleSignIn()}
        disabled={state === 'signingIn'}
        data-testid={BjjEireCompetitionAdminTestIds.SIGN_IN_BUTTON}
      >
        {signIn.button}
      </Button>
    </section>
  )
}
