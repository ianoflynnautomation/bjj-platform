import { http, HttpResponse } from 'msw'
import { describe, expect, it, vi } from 'vitest'
import { API_ROUTES } from '@/config/api-routes'
import {
  createStaffSession,
  STAFF_TOKEN,
} from '@/testing/factories/staff.factory'
import { server } from '@/testing/msw/server'
import { testApiUrl } from '@/testing/seed-helpers'
import { signInAsStaff, signOutOfStaff } from '@/testing/staff-session'

const { local } = vi.hoisted(() => ({ local: { value: false } }))

vi.mock('@/config/env', () => ({
  env: {
    API_URL: 'http://localhost',
    get LOCAL_SIGN_IN(): boolean {
      return local.value
    },
  },
}))

const {
  currentStaff,
  getAdminToken,
  hasAdminSession,
  holdsStaffSignIn,
  isAdminSignedIn,
  redeemSignInLink,
  requestSignInLink,
  signInLocally,
  signOutAdmin,
  STAFF_SIGNED_IN_COOKIE,
} = await import('@/lib/staff-auth')

const SESSION = API_ROUTES.staffSession

// Spec 007 slice 5, ADR-0024: the access token lives in memory; the HttpOnly refresh cookie continues a sign-in.
// ds-allow-hardcode:start: an issue number, not a colour
describe('staff session (#9101)', () => {
  // ds-allow-hardcode:end
  it('given no refresh cookie, when the session is checked, then nobody is signed in and no token is sent', async () => {
    expect(await hasAdminSession()).toBe(false)
    expect(await getAdminToken()).toBeNull()
    expect(isAdminSignedIn()).toBe(false)
  })

  it('given a refresh cookie, when a reloaded page checks the session, then the sign-in continues with the cookie', async () => {
    const sent = vi.spyOn(globalThis, 'fetch')
    signInAsStaff('MANAGER')

    expect(await hasAdminSession()).toBe(true)

    // The cookie is HttpOnly: only a request that includes credentials carries it.
    expect(sent).toHaveBeenCalledWith(
      testApiUrl(`${SESSION}/refresh`),
      expect.objectContaining({ method: 'POST', credentials: 'include' })
    )
    sent.mockRestore()
    expect(await getAdminToken()).toBe(STAFF_TOKEN)
    expect(currentStaff()?.role).toBe('MANAGER')
  })

  it('given a sign-in that has ended on the server, when its token is renewed, then the write is refused rather than sent unauthenticated', async () => {
    server.use(
      http.post(testApiUrl(`${SESSION}/refresh`), () =>
        HttpResponse.json({
          ...createStaffSession(),
          expiresAt: '2000-01-01T00:00:00Z',
        })
      )
    )
    await hasAdminSession()
    signOutOfStaff()

    await expect(getAdminToken()).rejects.toThrow('The staff sign-in ended')
    expect(isAdminSignedIn()).toBe(false)
  })

  // #8002: the header reads the marker; the admin gate still needs the session itself.
  it('given a reloaded page with the marker cookie, when nothing has checked the session, then a sign-in is held but not yet continued', () => {
    document.cookie = `${STAFF_SIGNED_IN_COOKIE}=1; Path=/`

    expect(holdsStaffSignIn()).toBe(true)
    expect(isAdminSignedIn()).toBe(false)

    document.cookie = `${STAFF_SIGNED_IN_COOKIE}=; Max-Age=0; Path=/`
  })

  it('given the marker of a sign-in the server has ended, when the session is checked, then the marker goes too', async () => {
    document.cookie = `${STAFF_SIGNED_IN_COOKIE}=1; Path=/`
    signOutOfStaff()

    expect(await hasAdminSession()).toBe(false)

    expect(holdsStaffSignIn()).toBe(false)
  })

  it('given the server cannot answer, when the session is checked, then the marker stays', async () => {
    document.cookie = `${STAFF_SIGNED_IN_COOKIE}=1; Path=/`
    server.use(
      http.post(testApiUrl(`${SESSION}/refresh`), () =>
        HttpResponse.json(null, { status: 503 })
      )
    )

    expect(await hasAdminSession()).toBe(false)

    expect(holdsStaffSignIn()).toBe(true)
    document.cookie = `${STAFF_SIGNED_IN_COOKIE}=; Max-Age=0; Path=/`
  })

  it('given an emailed link, when it is redeemed, then the staff member is signed in', async () => {
    let sent: unknown
    server.use(
      http.post(testApiUrl(`${SESSION}/link/redeem`), async ({ request }) => {
        sent = await request.json()
        return HttpResponse.json(createStaffSession('COACH'))
      })
    )

    expect(await redeemSignInLink('one-time-token')).toBe(true)

    expect(sent).toEqual({ token: 'one-time-token' })
    expect(currentStaff()?.role).toBe('COACH')
  })

  it('given a used or expired link, when it is redeemed, then nobody is signed in', async () => {
    server.use(
      http.post(testApiUrl(`${SESSION}/link/redeem`), () =>
        HttpResponse.json({ type: 'urn:bjjeire:unauthorized' }, { status: 401 })
      )
    )

    expect(await redeemSignInLink('spent')).toBe(false)
    expect(isAdminSignedIn()).toBe(false)
  })

  it('given an email, when a sign-in link is asked for, then the trimmed email is sent', async () => {
    let sent: unknown
    server.use(
      http.post(testApiUrl(`${SESSION}/link`), async ({ request }) => {
        sent = await request.json()
        return new HttpResponse(null, { status: 202 })
      })
    )

    await requestSignInLink('  coach@bjjeire.test ')

    expect(sent).toEqual({ email: 'coach@bjjeire.test' })
  })

  it('given a signed-in staff member, when they sign out, then the server ends the sign-in and the page forgets it', async () => {
    signInAsStaff()
    await hasAdminSession()
    let deleted = false
    server.use(
      http.delete(testApiUrl(SESSION), () => {
        deleted = true
        return new HttpResponse(null, { status: 204 })
      })
    )

    await signOutAdmin()

    expect(deleted).toBe(true)
    expect(isAdminSignedIn()).toBe(false)
  })

  it('given the server does not end the sign-in, when they sign out, then it fails and they stay signed in', async () => {
    signInAsStaff()
    await hasAdminSession()
    server.use(
      http.delete(testApiUrl(SESSION), () =>
        HttpResponse.json(null, { status: 503 })
      )
    )

    await expect(signOutAdmin()).rejects.toThrow()
    expect(isAdminSignedIn()).toBe(true)
  })
})

// ds-allow-hardcode:start: an issue number, not a colour
describe('local staff sign-in (ADR-0014, #9132)', () => {
  // ds-allow-hardcode:end
  it('given local development, when an email is typed, then the API signs in that staff login', async () => {
    local.value = true
    let sent: unknown
    server.use(
      http.post(testApiUrl(API_ROUTES.localSignIn), async ({ request }) => {
        sent = await request.text()
        return HttpResponse.json(createStaffSession('FRONT_DESK'))
      })
    )

    expect(await signInLocally(' desk@bjjeire.test ')).toBe(true)

    expect(JSON.parse(String(sent))).toEqual({ email: 'desk@bjjeire.test' })
    expect(currentStaff()?.role).toBe('FRONT_DESK')
    local.value = false
  })

  it('given local development, when the email is left blank, then the first owner is signed in with no body sent', async () => {
    let sent: string | undefined
    server.use(
      http.post(testApiUrl(API_ROUTES.localSignIn), async ({ request }) => {
        sent = await request.text()
        return HttpResponse.json(createStaffSession('OWNER'))
      })
    )

    expect(await signInLocally('')).toBe(true)

    expect(sent).toBe('')
    expect(currentStaff()?.role).toBe('OWNER')
  })
})
