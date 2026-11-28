import { QueryClient } from '@tanstack/react-query'
import { describe, it, expect, vi } from 'vitest'
import { prefetchRouteData } from '../route-prefetch'
import { RETIRED_NAME } from '@/testing/retired-name'
import { initialGymFilters } from '@/features/gyms/hooks/useGymsPage'
import { createFeatureFlagClient } from '@/features/feature-flags'

const ALL_ON = createFeatureFlagClient({ Stores: true, Merch: true })

describe('prefetchRouteData', () => {
  it('given a prefetchable route id, then it primes the same first-page query key the list page uses', () => {
    const queryClient = new QueryClient()
    const spy = vi.spyOn(queryClient, 'query').mockResolvedValue(undefined)

    prefetchRouteData(queryClient, 'gyms', ALL_ON)

    expect(spy).toHaveBeenCalledTimes(1)
    // Must match usePaginatedQuery's key: [...queryKeyBase, { ...params, page }].
    expect(spy.mock.calls[0][0]).toMatchObject({
      queryKey: ['gyms', { ...initialGymFilters, page: 1 }],
    })
  })

  // #6028: with the directory off, Shop shows merch only, so hovering it must not request stores.
  it.each([
    { Stores: true, Merch: false, prefetched: true },
    { Stores: true, Merch: true, prefetched: true },
    { Stores: false, Merch: true, prefetched: false },
  ])(
    'given Stores $Stores and Merch $Merch, when the Shop link is prefetched, then the store list is primed: $prefetched',
    ({ Stores, Merch, prefetched }) => {
      const queryClient = new QueryClient()
      const spy = vi.spyOn(queryClient, 'query').mockResolvedValue(undefined)

      prefetchRouteData(
        queryClient,
        'shop',
        createFeatureFlagClient({ Stores, Merch })
      )

      const storeQueries = spy.mock.calls.filter(
        ([options]) => options.queryKey[0] === 'stores'
      )
      expect(storeQueries).toHaveLength(prefetched ? 1 : 0)
    }
  )

  it('given a route with no list query (about) or an unknown id, then it does not prefetch', () => {
    const queryClient = new QueryClient()
    const spy = vi.spyOn(queryClient, 'query').mockResolvedValue(undefined)

    prefetchRouteData(queryClient, 'about', ALL_ON)
    prefetchRouteData(queryClient, 'does-not-exist', ALL_ON)
    // #3016: the BJJ Éire competitions list page is gone, so there is nothing to prime.
    prefetchRouteData(queryClient, `${RETIRED_NAME}s`, ALL_ON)
    prefetchRouteData(queryClient, 'bjjeire-competitions', ALL_ON)

    expect(spy).not.toHaveBeenCalled()
  })
})
