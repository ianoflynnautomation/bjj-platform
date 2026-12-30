import { vi } from 'vitest'
import type * as StaffAuth from '@/lib/staff-auth'

/**
 * The pact project must not load MSAL. The SPA client still decides when a
 * request carries the account token; this only supplies the token value.
 */
vi.mock('@/lib/account-auth', async () => {
  const { pactAuth } = await import('./pact-setup')
  return {
    LOCAL_ACCOUNT_SESSION_KEY: 'bjjeire.localCompetitorSession',
    usesLocalAccountSignIn: (): boolean => false,
    hasAccountSession: (): Promise<boolean> =>
      Promise.resolve(pactAuth.token !== null),
    getAccountToken: (): Promise<string | null> =>
      Promise.resolve(pactAuth.token),
    signInAccount: (): Promise<boolean> => Promise.resolve(false),
    signOutAccount: (): Promise<void> => Promise.resolve(),
    forgetAccount: (): Promise<void> => Promise.resolve(),
  }
})

/**
 * The staff session itself is under contract, so only the token an admin request carries is
 * supplied here. Everything else is the SPA's real sign-in code.
 */
vi.mock('@/lib/staff-auth', async importOriginal => {
  const actual = await importOriginal<typeof StaffAuth>()
  const { pactAuth } = await import('./pact-setup')
  return {
    ...actual,
    getAdminToken: (): Promise<string | null> =>
      pactAuth.staffToken === null
        ? actual.getAdminToken()
        : Promise.resolve(pactAuth.staffToken),
  }
})
