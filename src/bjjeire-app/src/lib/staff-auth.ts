// The staff member's session (spec 007 slice 5, ADR-0024). The organisation
// issues its own staff tokens: a passkey or an emailed link signs in, the API
// sets an HttpOnly refresh cookie on /api/v1/staff/session, and the 15-minute
// access token lives only in this module's memory. A reload refreshes from the
// cookie. In local development (ADR-0014) the API's local sign-in issues the
// same session for a typed email, without a passkey.
import { env } from '@/config/env'
import { API_ROUTES } from '@/config/api-routes'
import { logger } from '@/lib/logger'
import { createPasskey, getPasskey } from '@/lib/webauthn'
import type {
  PasskeyOptionsDto,
  StaffMeDto,
  StaffPasskeyDto,
  StaffSessionDto,
} from '@/types/staff'

/** Refresh this long before the access token ends, so no request carries a token about to expire. */
const REFRESH_MARGIN_MS = 60_000

/**
 * The API sets this readable cookie beside the HttpOnly refresh cookie, with the same life. It holds no secret and
 * opens nothing: it only says that this browser holds a staff sign-in, so the header can tell after a reload.
 */
export const STAFF_SIGNED_IN_COOKIE = 'bjj_staff_signed_in'
const UNAUTHORIZED = 401

let session: StaffSessionDto | null = null
let refreshing: Promise<StaffSessionDto | null> | null = null
const sessionListeners = new Set<() => void>()

function isSession(value: unknown): value is StaffSessionDto {
  if (typeof value !== 'object' || value === null) {
    return false
  }
  const { accessToken, expiresAt, staff } = value as Record<string, unknown>
  return (
    typeof accessToken === 'string' &&
    typeof expiresAt === 'string' &&
    typeof staff === 'object' &&
    staff !== null
  )
}

function remember(next: StaffSessionDto | null): StaffSessionDto | null {
  session = next
  for (const listener of sessionListeners) {
    listener()
  }
  return next
}

function fresh(current: StaffSessionDto | null): current is StaffSessionDto {
  return (
    current !== null &&
    Date.parse(current.expiresAt) - REFRESH_MARGIN_MS > Date.now()
  )
}

async function post(path: string, body?: unknown): Promise<Response> {
  return fetch(`${env.API_URL}${path}`, {
    method: 'POST',
    credentials: 'include',
    headers: { 'Content-Type': 'application/json' },
    body: body === undefined ? '' : JSON.stringify(body),
  })
}

async function sessionFrom(
  response: Response
): Promise<StaffSessionDto | null> {
  if (!response.ok) {
    return null
  }
  const body: unknown = await response.json()
  return isSession(body) ? body : null
}

/** Exchanges the refresh cookie for a new session, once at a time. Null when there is no sign-in to continue. */
function refresh(): Promise<StaffSessionDto | null> {
  refreshing ??= post(`${API_ROUTES.staffSession}/refresh`)
    .then(response => {
      if (response.status === UNAUTHORIZED) {
        dropSignedInMarker()
      }
      return sessionFrom(response)
    })
    .catch((error: unknown) => {
      logger.debug('No staff session to continue', error)
      return null
    })
    .then(remember)
    .finally(() => {
      refreshing = null
    })
  return refreshing
}

function hasSignedInMarker(): boolean {
  return document.cookie
    .split('; ')
    .some(cookie => cookie.startsWith(`${STAFF_SIGNED_IN_COOKIE}=`))
}

/** The server no longer knows the sign-in (expired, or the login was removed), so the marker is wrong. */
function dropSignedInMarker(): void {
  document.cookie = `${STAFF_SIGNED_IN_COOKIE}=; Max-Age=0; Path=/; Secure; SameSite=Strict`
}

/** Calls `listener` whenever a staff member signs in or out. Returns the unsubscribe. */
export function subscribeToAdminSession(listener: () => void): () => void {
  sessionListeners.add(listener)
  return () => {
    sessionListeners.delete(listener)
  }
}

/** Whether this page holds a staff session, without asking the API. False after a reload until it is continued. */
export function isAdminSignedIn(): boolean {
  return session !== null
}

/**
 * Whether this browser holds a staff sign-in, without asking the API (#8002). True after a reload, before the session is
 * continued. It never refreshes: a refresh cookie works once, so doing that on every page would let two tabs loading
 * together, or a page left mid-refresh, end the sign-in.
 */
export function holdsStaffSignIn(): boolean {
  return session !== null || hasSignedInMarker()
}

/** The signed-in staff member as the last sign-in or refresh described them; null when signed out. */
export function currentStaff(): StaffMeDto | null {
  return session?.staff ?? null
}

/** Whether sign-in uses the API's local sign-in rather than passkeys (ADR-0014). */
export function usesLocalSignIn(): boolean {
  return env.LOCAL_SIGN_IN
}

/** Whether a staff member is signed in, continuing the sign-in from the refresh cookie after a reload. */
export async function hasAdminSession(): Promise<boolean> {
  if (fresh(session)) {
    return true
  }
  return (await refresh()) !== null
}

/** Signs in with a passkey on this device. Resolves false when nothing verified. */
export async function signInAdmin(): Promise<boolean> {
  const options = await post(`${API_ROUTES.staffSession}/passkey/options`)
  if (!options.ok) {
    return false
  }
  const { ceremonyId, publicKey } = (await options.json()) as PasskeyOptionsDto
  const credential = await getPasskey(publicKey)
  const response = await post(`${API_ROUTES.staffSession}/passkey`, {
    ceremonyId,
    credential,
  })
  return remember(await sessionFrom(response)) !== null
}

/** Local development only: signs in as this staff email, or the first owner when blank (ADR-0014). */
export async function signInLocally(email: string): Promise<boolean> {
  const trimmed = email.trim()
  const response = await post(
    API_ROUTES.localSignIn,
    trimmed === '' ? undefined : { email: trimmed }
  )
  if (!response.ok) {
    logger.warn('Local sign-in refused', { status: response.status })
  }
  return remember(await sessionFrom(response)) !== null
}

/** Asks for a sign-in link by email. The API answers the same whether or not the email is staff. */
export async function requestSignInLink(email: string): Promise<void> {
  const response = await post(`${API_ROUTES.staffSession}/link`, {
    email: email.trim(),
  })
  if (!response.ok) {
    throw new Error(`Sign-in link request failed: ${response.status}`)
  }
}

/** Signs in with a mailed link: an invitation, a sign-in link or a support link. False when it is not valid. */
export async function redeemSignInLink(token: string): Promise<boolean> {
  const response = await post(`${API_ROUTES.staffSession}/link/redeem`, {
    token,
  })
  return remember(await sessionFrom(response)) !== null
}

/** Registers a passkey on this device for the signed-in staff member. */
export async function registerPasskey(label: string): Promise<StaffPasskeyDto> {
  const token = await getAdminToken()
  if (token === null) {
    throw new Error('Sign in before registering a passkey')
  }
  const authorised = (path: string, body?: unknown): Promise<Response> =>
    fetch(`${env.API_URL}${path}`, {
      method: 'POST',
      credentials: 'include',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${token}`,
      },
      body: body === undefined ? '' : JSON.stringify(body),
    })
  const options = await authorised(`${API_ROUTES.staffMe}/passkey/options`)
  if (!options.ok) {
    throw new Error(`Passkey options refused: ${options.status}`)
  }
  const { ceremonyId, publicKey } = (await options.json()) as PasskeyOptionsDto
  const credential = await createPasskey(publicKey)
  const saved = await authorised(`${API_ROUTES.staffMe}/passkey`, {
    ceremonyId,
    credential,
    label,
  })
  if (!saved.ok) {
    throw new Error(`Passkey not registered: ${saved.status}`)
  }
  const passkey = (await saved.json()) as StaffPasskeyDto
  if (session !== null) {
    remember({
      ...session,
      staff: {
        ...session.staff,
        passkeys: [...session.staff.passkeys, passkey],
      },
    })
  }
  return passkey
}

/**
 * Ends the sign-in on the server and here; every admin page then asks for the sign-in again (#8004).
 * Rejects, still signed in, when the server did not end it, so the refresh cookie cannot sign
 * the browser straight back in.
 */
export async function signOutAdmin(): Promise<void> {
  const response = await fetch(`${env.API_URL}${API_ROUTES.staffSession}`, {
    method: 'DELETE',
    credentials: 'include',
  })
  if (!response.ok) {
    throw new Error(`Staff sign-out failed: ${response.status}`)
  }
  remember(null)
}

/**
 * The staff bearer token, refreshed when it is about to end; null when nobody is signed in.
 * Rejects when a sign-in this page held could not be continued, so a write is never sent
 * unauthenticated by mistake.
 */
export async function getAdminToken(): Promise<string | null> {
  if (fresh(session)) {
    return session.accessToken
  }
  const hadSession = session !== null
  const renewed = await refresh()
  if (renewed === null && hadSession) {
    throw new Error('The staff sign-in ended')
  }
  return renewed?.accessToken ?? null
}

/** Forgets the session in memory without asking the API. Tests call it between cases. */
export function resetAdminSessionForTests(): void {
  session = null
  refreshing = null
}
