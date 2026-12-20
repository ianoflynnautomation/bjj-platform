import { http, HttpResponse } from 'msw'
import { afterEach, beforeEach, describe, it, expect, vi } from 'vitest'
import { API_BASE_PATH } from '@/config/api-routes'
import { server } from '@/testing/msw/server'
import { testApiUrl } from '@/testing/seed-helpers'

interface MockMsal {
  initialize: ReturnType<typeof vi.fn<() => Promise<void>>>
  getAllAccounts: ReturnType<typeof vi.fn<() => object[]>>
  acquireTokenSilent: ReturnType<
    typeof vi.fn<() => Promise<{ accessToken: string }>>
  >
  loginPopup: ReturnType<typeof vi.fn<() => Promise<object>>>
  logoutPopup: ReturnType<typeof vi.fn<(request?: object) => Promise<void>>>
}

const { mockGetAdminToken, accountMsal } = vi.hoisted(() => {
  const make = (token: string): MockMsal => ({
    initialize: vi.fn<() => Promise<void>>(() => Promise.resolve()),
    getAllAccounts: vi.fn<() => object[]>(() => []),
    acquireTokenSilent: vi.fn<() => Promise<{ accessToken: string }>>(() =>
      Promise.resolve({ accessToken: token })
    ),
    loginPopup: vi.fn<() => Promise<object>>(),
    logoutPopup: vi.fn<(request?: object) => Promise<void>>(() =>
      Promise.resolve()
    ),
  })
  return {
    mockGetAdminToken: vi.fn<() => Promise<string | null>>(() =>
      Promise.resolve('staff-token')
    ),
    accountMsal: make('competitor-token'),
  }
})

vi.mock('@/config/env', () => ({
  env: { API_URL: 'http://localhost' },
}))
vi.mock('@/lib/staff-auth', () => ({ getAdminToken: mockGetAdminToken }))
vi.mock('@/lib/account-msal-config', () => ({
  accountMsalInstance: accountMsal,
  accountLoginRequest: { scopes: ['access_as_account'] },
}))

const { api } = await import('@/lib/api-client')
const { hasAccountSession, signInAccount, signOutAccount } =
  await import('@/lib/account-auth')

const BASE = testApiUrl(API_BASE_PATH)

function captureAuthorization(
  method: 'get' | 'put' | 'post' | 'delete',
  path: string
): { header: string | null | undefined } {
  const seen: { header: string | null | undefined } = { header: undefined }
  server.use(
    http[method](`${BASE}/${path}`, ({ request }) => {
      seen.header = request.headers.get('Authorization')
      return HttpResponse.json({ ok: true })
    })
  )
  return seen
}

beforeEach(() => {
  accountMsal.getAllAccounts.mockReturnValue([{ username: 'aoife' }])
})

afterEach(() => {
  vi.clearAllMocks()
})

describe('api client: the competitor token (ADR-0012)', () => {
  it.each([
    ['get', 'account/me'],
    ['put', 'account/me'],
    ['delete', 'account/me'],
    ['get', 'account/me/competitions'],
    ['get', 'registration/me'],
    ['post', 'registration'],
    ['get', 'competition/0123456789abcdef01234567/eligible-division'],
    ['get', 'me/booking'],
    ['post', 'me/booking'],
    ['delete', 'me/booking/0123456789abcdef01234567'],
    ['get', 'me/check-in'],
    ['get', 'me/push-subscription'],
    ['post', 'me/push-subscription'],
    ['put', 'me/notification-kinds'],
    ['get', 'me/organisations'],
  ] as const)(
    'given both people are signed in, when %s %s is sent, then the competitor token is attached and the organiser token is never fetched',
    async (method, path) => {
      const seen = captureAuthorization(method, path)

      await api[method](path)

      expect(seen.header).toBe('Bearer competitor-token')
      expect(mockGetAdminToken).not.toHaveBeenCalled()
    }
  )

  it('given the organiser is signed in, when an organiser write is sent, then the organiser token is attached, never the competitor one', async () => {
    const seen = captureAuthorization('post', 'competition')

    await api.post('competition', {})

    expect(seen.header).toBe('Bearer staff-token')
    expect(accountMsal.acquireTokenSilent).not.toHaveBeenCalled()
  })

  it('given no competitor is signed in, when a competitor route is called, then no token is attached', async () => {
    accountMsal.getAllAccounts.mockReturnValue([])
    const seen = captureAuthorization('get', 'account/me')

    await api.get('account/me')

    expect(seen.header).toBeNull()
    expect(mockGetAdminToken).not.toHaveBeenCalled()
  })

  it('given a public competition read, when it is sent, then no token of either kind is attached', async () => {
    const seen = captureAuthorization('get', 'competition/bjjeire')

    await api.get('competition/bjjeire')

    expect(seen.header).toBeNull()
    expect(accountMsal.acquireTokenSilent).not.toHaveBeenCalled()
  })
})

describe('competitor auth with the competitor tenant', () => {
  it('given no account, when the competitor signs in through the popup, then they are signed in', async () => {
    accountMsal.getAllAccounts
      .mockReturnValueOnce([])
      .mockReturnValue([{ username: 'aoife' }])

    expect(await hasAccountSession()).toBe(false)
    expect(await signInAccount()).toBe(true)
    expect(accountMsal.loginPopup).toHaveBeenCalledWith({
      scopes: ['access_as_account'],
    })
  })

  it('given a signed-in competitor, when they sign out, then the competitor tenant signs them out', async () => {
    await signOutAccount()

    expect(accountMsal.logoutPopup).toHaveBeenCalledWith(
      expect.objectContaining({ account: { username: 'aoife' } })
    )
  })
})
