import { useEffect, useState, type JSX, type ReactNode } from 'react'
import { useQueryClient, type Query } from '@tanstack/react-query'
import LoadingState from '@/components/ui/state/loading-state'
import { uiContent } from '@/config/ui-content'
import { SHOP_SETTINGS_KEY } from '@/features/merch-admin/api/query-keys'
import { StaffSignInPanel } from '@/features/staff/components/staff-sign-in-panel'
import { hasAdminSession, signOutAdmin } from '@/lib/staff-auth'
import { logger } from '@/lib/logger'
import {
  AdminSessionContext,
  useAdminSignedIn,
  type AdminSession,
} from '../hooks/useAdminSession'

const { signIn } = uiContent.staff

interface AdminSignInGateProps {
  children: ReactNode
  /** What the staff member signs in to do; the admin area's wording by default. */
  message?: string
}

/** Every admin read is cached under an `admin-` key, or is the shop's settings. */
function isAdminQuery(query: Query): boolean {
  const [name] = query.queryKey
  return (
    (typeof name === 'string' && name.startsWith('admin-')) ||
    name === SHOP_SETTINGS_KEY[0]
  )
}

/**
 * Shows the admin screens only to a signed-in staff member (spec 007 slice 5,
 * ADR-0024). A reload continues the sign-in from the refresh cookie. The API
 * is what refuses everyone else (#5004, #8006, #9103); this keeps the screens
 * from loading data they cannot have. An account holder's sign-in is a
 * different one and never opens it (#8006).
 */
export const AdminSignInGate = function AdminSignInGate({
  children,
  message,
}: AdminSignInGateProps): JSX.Element {
  const queryClient = useQueryClient()
  const [checked, setChecked] = useState(false)
  const signedIn = useAdminSignedIn()

  useEffect((): (() => void) => {
    let active = true
    hasAdminSession()
      .catch((error: unknown) => {
        logger.warn('Staff sign-in check failed', error)
        return false
      })
      .finally(() => {
        if (active) {
          setChecked(true)
        }
      })
    return () => {
      active = false
    }
  }, [])

  const session: AdminSession = {
    signOut: async () => {
      await signOutAdmin()
      queryClient.removeQueries({ predicate: isAdminQuery })
    },
  }

  if (!checked && !signedIn) {
    return <LoadingState message={signIn.checking} />
  }
  if (signedIn) {
    return <AdminSessionContext value={session}>{children}</AdminSessionContext>
  }
  // A sign-in announces itself through the session store, which re-renders this gate.
  return <StaffSignInPanel message={message} />
}
