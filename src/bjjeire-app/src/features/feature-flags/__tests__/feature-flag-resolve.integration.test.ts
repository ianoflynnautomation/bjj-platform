import { http, HttpResponse } from 'msw'
import { describe, it, expect, afterEach } from 'vitest'
import { API_ROUTES } from '@/config/api-routes'
import { server } from '@/testing/msw/server'
import { testApiUrl } from '@/testing/seed-helpers'
import { DEFAULT_FLAGS } from '../definitions'
import { loadFeatureFlags, TEST_OVERRIDES_GLOBAL } from '../resolve'

const API = testApiUrl(API_ROUTES.featureFlags)

afterEach(() => {
  Reflect.deleteProperty(globalThis, TEST_OVERRIDES_GLOBAL)
})

describe('loadFeatureFlags', () => {
  it('given the API returns flags, when flags are loaded, then the response is merged into the defaults', async () => {
    server.use(http.get(API, () => HttpResponse.json({ Competitions: true })))
    const flags = await loadFeatureFlags()
    expect(flags.Competitions).toBe(true)
    expect(flags.Merch).toBe(DEFAULT_FLAGS.Merch)
  })

  it('given the API request fails, when flags are loaded, then the fail-closed defaults are used', async () => {
    server.use(http.get(API, () => HttpResponse.json(null, { status: 500 })))
    const flags = await loadFeatureFlags()
    expect(flags).toEqual(DEFAULT_FLAGS)
    expect(flags.Competitions).toBe(false) // #5038
    expect(flags.Merch).toBe(false) // #6026
  })

  it('given a test override global, when flags are loaded, then overrides win over the API and defaults', async () => {
    server.use(http.get(API, () => HttpResponse.json({ Merch: false })))
    ;(globalThis as Record<string, unknown>)[TEST_OVERRIDES_GLOBAL] = {
      Competitions: true,
      Merch: true,
    }
    const flags = await loadFeatureFlags()
    expect(flags.Competitions).toBe(true)
    expect(flags.Merch).toBe(true)
  })

  it('given a stale backend with unknown keys, when flags are loaded, then the unknown keys are dropped', async () => {
    server.use(
      http.get(API, () => HttpResponse.json({ Merch: true, Gyms: true }))
    )
    const flags = await loadFeatureFlags()
    expect(flags.Merch).toBe(true)
    // #9011: a retired directory switch from a stale backend is dropped.
    expect((flags as Record<string, unknown>).Gyms).toBeUndefined()
  })

  it('#9162: given the API names the competitions switch Competitions, when flags are loaded, then competitions follow it', async () => {
    server.use(
      http.get(API, () =>
        HttpResponse.json({ Competitions: true, Merch: true })
      )
    )
    const flags = await loadFeatureFlags()
    expect(flags.Competitions).toBe(true)
    expect(flags.Merch).toBe(true)
  })

  it('#9162: given a stale backend that still sends BjjEireCompetitions, when flags are loaded, then competitions stay off', async () => {
    server.use(
      http.get(API, () =>
        HttpResponse.json({ BjjEireCompetitions: true, Merch: true })
      )
    )
    const flags = await loadFeatureFlags()
    expect(flags.Competitions).toBe(false)
    expect(
      (flags as Record<string, unknown>).BjjEireCompetitions
    ).toBeUndefined()
    expect(flags.Merch).toBe(true)
  })

  it('given a stale backend with non-boolean values, when flags are loaded, then those flags fall back to defaults', async () => {
    server.use(http.get(API, () => HttpResponse.json({ Merch: 'yes' })))
    const flags = await loadFeatureFlags()
    expect(flags.Merch).toBe(DEFAULT_FLAGS.Merch)
  })
})
