import { QueryClient } from '@tanstack/react-query'
import { describe, it, expect, vi } from 'vitest'
import { prefetchRouteData } from '../route-prefetch'
import { RETIRED_NAME } from '@/testing/retired-name'
import { UPCOMING_BJJEIRE_COMPETITIONS_KEY } from '@/features/bjjeire-competitions/hooks/useUpcomingBjjEireCompetitions'
import { createFeatureFlagClient } from '@/features/feature-flags'

const ALL_ON = createFeatureFlagClient({
  BjjEireCompetitions: true,
  Merch: true,
})

describe('prefetchRouteData', () => {
  // #9006: Competitions reads the upcoming BJJ Éire competitions; hovering it primes that exact query.
  it('given the Competitions link, when it is prefetched, then it primes the query Competitions reads', () => {
    const queryClient = new QueryClient()
    const spy = vi.spyOn(queryClient, 'query').mockResolvedValue(undefined)

    prefetchRouteData(queryClient, 'competitions', ALL_ON)

    expect(spy).toHaveBeenCalledTimes(1)
    expect(spy.mock.calls[0][0]).toMatchObject({
      queryKey: UPCOMING_BJJEIRE_COMPETITIONS_KEY,
    })
  })

  // #9001: the retired directory has nothing left to prime.
  it('given a route with no list query (about, shop), a retired id or an unknown id, then it does not prefetch', () => {
    const queryClient = new QueryClient()
    const spy = vi.spyOn(queryClient, 'query').mockResolvedValue(undefined)

    for (const id of [
      'about',
      'shop',
      'gyms',
      'events',
      'does-not-exist',
      `${RETIRED_NAME}s`,
    ]) {
      prefetchRouteData(queryClient, id, ALL_ON)
    }

    expect(spy).not.toHaveBeenCalled()
  })

  // #3014: no BJJ Éire competition request while the feature is off.
  it('given BjjEireCompetitions off, when Competitions is prefetched, then nothing is requested', () => {
    const queryClient = new QueryClient()
    const spy = vi.spyOn(queryClient, 'query').mockResolvedValue(undefined)

    prefetchRouteData(
      queryClient,
      'competitions',
      createFeatureFlagClient({ BjjEireCompetitions: false, Merch: true })
    )

    expect(spy).not.toHaveBeenCalled()
  })
})
