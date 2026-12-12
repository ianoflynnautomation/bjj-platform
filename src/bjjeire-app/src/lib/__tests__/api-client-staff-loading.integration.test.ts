import { http, HttpResponse } from 'msw'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { API_BASE_PATH } from '@/config/api-routes'
import { server } from '@/testing/msw/server'
import { testApiUrl } from '@/testing/seed-helpers'

const { staffAuthLoaded, getAdminToken } = vi.hoisted(() => ({
  staffAuthLoaded: vi.fn(),
  getAdminToken: vi.fn<() => Promise<string | null>>(() =>
    Promise.resolve('staff-token')
  ),
}))

vi.mock('@/config/env', () => ({
  env: { API_URL: 'http://localhost' },
}))

vi.mock('@/lib/staff-auth', () => {
  staffAuthLoaded()
  return { getAdminToken }
})

const BASE = testApiUrl(API_BASE_PATH)

beforeEach(() => {
  vi.resetModules()
  vi.clearAllMocks()
})

describe('staff sign-in loading', () => {
  it('given a public GET, when it is sent, then the staff sign-in code is never loaded', async () => {
    server.use(http.get(`${BASE}/items`, () => HttpResponse.json({ ok: true })))
    const { api } = await import('@/lib/api-client')

    await api.get('items')

    expect(staffAuthLoaded).not.toHaveBeenCalled()
  })

  it('given a write, when it is sent, then the staff token is asked for once and attached', async () => {
    let authorization: string | null = null
    server.use(
      http.post(`${BASE}/items`, ({ request }) => {
        authorization = request.headers.get('Authorization')
        return HttpResponse.json({ ok: true })
      })
    )
    const { api } = await import('@/lib/api-client')

    await api.post('items', { name: 'x' })

    expect(getAdminToken).toHaveBeenCalledOnce()
    expect(authorization).toBe('Bearer staff-token')
  })
})
