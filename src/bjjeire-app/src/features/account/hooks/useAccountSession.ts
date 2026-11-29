import { createContext, use } from 'react'

export interface AccountSession {
  /** Signs out of the competitor tenant and shows the sign-in again. */
  signOut: () => Promise<void>
  /** Forgets the competitor on this site only, with no popup; used after account deletion. */
  forget: () => Promise<void>
}

export const AccountSessionContext = createContext<AccountSession | null>(null)

/** The session of the competitor the gate let through. */
export function useAccountSession(): AccountSession {
  const session = use(AccountSessionContext)
  if (session === null) {
    throw new Error('useAccountSession is used outside AccountSignInGate')
  }
  return session
}
