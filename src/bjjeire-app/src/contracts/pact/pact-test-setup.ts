import { vi } from 'vitest'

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
