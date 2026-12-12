import { createContext, use, useSyncExternalStore } from 'react'
import { isAdminSignedIn, subscribeToAdminSession } from '@/lib/staff-auth'

export interface AdminSession {
  /** Ends the staff sign-in; every admin page then asks for the sign-in again (#8004). */
  signOut: () => Promise<void>
}

export const AdminSessionContext = createContext<AdminSession | null>(null)

/** The session of the staff member the gate let through. */
export function useAdminSession(): AdminSession {
  const session = use(AdminSessionContext)
  if (session === null) {
    throw new Error('useAdminSession is used outside AdminSignInGate')
  }
  return session
}

/** Whether a staff member is signed in in this browser, kept current as they sign in and out (#8002). */
export function useAdminSignedIn(): boolean {
  return useSyncExternalStore(subscribeToAdminSession, isAdminSignedIn)
}
