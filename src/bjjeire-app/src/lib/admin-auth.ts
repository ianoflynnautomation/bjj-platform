// The organiser's token, from Entra through MSAL, or in local development from
// the API's local sign-in (ADR-0014). `VITE_APP_LOCAL_SIGN_IN` is baked in at
// build time (ADR-0006) and set only by the local compose override. A build
// that has it by mistake still gets nothing: only the local API issues tokens.
import { env } from '@/config/env'
import { API_ROUTES } from '@/config/api-routes'
import { logger } from '@/lib/logger'
import type * as MsalConfig from '@/lib/msal-config'

export const LOCAL_SESSION_KEY = 'bjjeire.localOrganiserSession'

interface LocalSession {
  accessToken: string
  expiresAt: string
}

function isLocalSession(value: unknown): value is LocalSession {
  if (typeof value !== 'object' || value === null) {
    return false
  }
  const { accessToken, expiresAt } = value as Record<string, unknown>
  return typeof accessToken === 'string' && typeof expiresAt === 'string'
}

function readLocalSession(): LocalSession | null {
  const raw = sessionStorage.getItem(LOCAL_SESSION_KEY)
  if (raw === null) {
    return null
  }
  try {
    const session: unknown = JSON.parse(raw)
    if (isLocalSession(session) && Date.parse(session.expiresAt) > Date.now()) {
      return session
    }
  } catch {
    // Unreadable: treat as signed out.
  }
  sessionStorage.removeItem(LOCAL_SESSION_KEY)
  return null
}

async function signInLocally(): Promise<boolean> {
  try {
    const response = await fetch(`${env.API_URL}${API_ROUTES.localSignIn}`, {
      method: 'POST',
    })
    if (!response.ok) {
      logger.warn('Local sign-in refused', { status: response.status })
      return false
    }
    const session: unknown = await response.json()
    if (!isLocalSession(session)) {
      return false
    }
    sessionStorage.setItem(LOCAL_SESSION_KEY, JSON.stringify(session))
    return true
  } catch (error) {
    logger.warn('Local sign-in failed', error)
    return false
  }
}

type MsalConfigModule = typeof MsalConfig

let msalConfig: Promise<MsalConfigModule> | undefined

/**
 * Loads MSAL on demand, once: public pages never fetch it, and an admin page
 * that sends several reads at once shares one import.
 */
function loadMsalConfig(): Promise<MsalConfigModule> {
  msalConfig ??= import('@/lib/msal-config')
  return msalConfig
}

// Whether this browser holds an organiser session, for the header's Admin
// link (#8002). MSAL keeps its cache in memory, so a Microsoft session lasts
// as long as the page; this mirrors what the last check, sign-in or sign-out
// found, without loading MSAL on a public page.
let microsoftSignedIn = false
const sessionListeners = new Set<() => void>()

function announce(signedIn: boolean): boolean {
  microsoftSignedIn = signedIn
  for (const listener of sessionListeners) {
    listener()
  }
  return signedIn
}

/** Calls `listener` whenever the organiser signs in or out. Returns the unsubscribe. */
export function subscribeToAdminSession(listener: () => void): () => void {
  sessionListeners.add(listener)
  return () => {
    sessionListeners.delete(listener)
  }
}

/** Whether an organiser is signed in, as far as this page knows, without loading MSAL. */
export function isAdminSignedIn(): boolean {
  return usesLocalSignIn() ? readLocalSession() !== null : microsoftSignedIn
}

/** Whether `signInAdmin` uses local sign-in rather than Microsoft. */
export function usesLocalSignIn(): boolean {
  return env.LOCAL_SIGN_IN
}

/**
 * Set when the organiser signs out, so no later check in this browser, in any
 * tab, signs them straight back in from Entra's session, even if Entra's own
 * sign-out did not finish. A marker in localStorage, never a token.
 */
export const ORGANISER_SIGNED_OUT_KEY = 'bjjeire.organiserSignedOut'

/**
 * Whether an organiser is signed in. MSAL's cache lives in memory, so a
 * bookmark, a reload or a new browser tab starts with no account: then this
 * asks Entra, in a hidden frame, whether the organiser is still signed in
 * there (#8004). That fails, and the sign-in shows, when there is no Entra
 * session or the browser blocks the frame's cookies.
 */
export async function hasAdminSession(): Promise<boolean> {
  if (usesLocalSignIn()) {
    return announce(readLocalSession() !== null)
  }
  // Loaded on demand: public pages never fetch MSAL.
  const { msalInstance, loginRequest } = await loadMsalConfig()
  await msalInstance.initialize()
  if (msalInstance.getAllAccounts().length > 0) {
    return announce(true)
  }
  if (localStorage.getItem(ORGANISER_SIGNED_OUT_KEY) !== null) {
    return announce(false)
  }
  try {
    await msalInstance.ssoSilent(loginRequest)
  } catch (error) {
    // Expected for anyone without an Entra session: not a failure.
    logger.debug('No organiser session to restore silently', error)
  }
  return announce(msalInstance.getAllAccounts().length > 0)
}

/** Signs the organiser in. Resolves false when they are still signed out. */
export async function signInAdmin(): Promise<boolean> {
  if (usesLocalSignIn()) {
    return announce(await signInLocally())
  }
  const { msalInstance, loginRequest } = await loadMsalConfig()
  await msalInstance.initialize()
  await msalInstance.loginPopup(loginRequest)
  const signedIn = msalInstance.getAllAccounts().length > 0
  if (signedIn) {
    localStorage.removeItem(ORGANISER_SIGNED_OUT_KEY)
  }
  return announce(signedIn)
}

/**
 * Signs the organiser out of this site and of the workforce tenant, so every
 * admin page asks for the sign-in again (#8004).
 */
export async function signOutAdmin(): Promise<void> {
  if (usesLocalSignIn()) {
    sessionStorage.removeItem(LOCAL_SESSION_KEY)
    announce(false)
    return
  }
  localStorage.setItem(ORGANISER_SIGNED_OUT_KEY, 'true')
  const { msalInstance } = await loadMsalConfig()
  await msalInstance.initialize()
  const accounts = msalInstance.getAllAccounts()
  if (accounts.length > 0) {
    await msalInstance.logoutPopup({
      account: accounts[0],
      mainWindowRedirectUri: globalThis.location.href,
    })
  }
  announce(false)
}

/**
 * The organiser's bearer token, or null when nobody is signed in.
 * Rejects when a Microsoft session exists but no token can be had, so a write
 * is never sent unauthenticated by mistake.
 */
export async function getAdminToken(): Promise<string | null> {
  if (usesLocalSignIn()) {
    return readLocalSession()?.accessToken ?? null
  }
  const { msalInstance, loginRequest } = await loadMsalConfig()
  await msalInstance.initialize()
  const accounts = msalInstance.getAllAccounts()
  if (accounts.length === 0) {
    return null
  }
  const result = await msalInstance.acquireTokenSilent({
    ...loginRequest,
    account: accounts[0],
  })
  return result.accessToken
}
