import { renderHook } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { makeFeatureFlagWrapper } from '@/testing/render-utils'
import { featureAtLocation } from '../feature-at-location'
import { useFeatureAtLocation } from '../hooks/use-feature-at-location'
import {
  FEATURE_FLAG_REFRESH_MS,
  featureFlagQueryOptions,
  featureLocationsQueryOptions,
} from '../query-options'

const DUBLIN = 'bbbbbbbbbbbbbbbbbbbbbbbb'
const CORK = 'cccccccccccccccccccccccc'

describe('featureAtLocation', () => {
  // #9206
  it('given booking on only in Dublin, when Cork is asked, then booking is off there and on in Dublin', () => {
    const locations = {
      [DUBLIN]: { Booking: true, Gym: true },
      [CORK]: { Booking: false, Gym: true },
    }

    expect(featureAtLocation('Booking', DUBLIN, true, locations)).toBe(true)
    expect(featureAtLocation('Booking', CORK, true, locations)).toBe(false)
    expect(featureAtLocation('Booking', undefined, true, locations)).toBe(true)
  })

  it('given competitions, when a location is asked, then the flat switch is the answer', () => {
    expect(
      featureAtLocation('Competitions', DUBLIN, true, {
        [DUBLIN]: { Booking: false },
      })
    ).toBe(true)
    expect(featureAtLocation('Merch', DUBLIN, false, {})).toBe(false)
  })

  it('given a location the map does not list, when a gym flag is asked, then it fails closed', () => {
    expect(
      featureAtLocation('Gym', CORK, true, { [DUBLIN]: { Gym: true } })
    ).toBe(false)
  })
})

describe('useFeatureAtLocation', () => {
  it('given no location, when the hook reads a flag, then it uses the flat switch and does not need the locations document', () => {
    const { result } = renderHook(() => useFeatureAtLocation('Gym'), {
      wrapper: makeFeatureFlagWrapper({ Gym: true }),
    })

    expect(result.current).toBe(true)
  })

  it('given competitions at a location, when the hook reads it, then the flat switch is the answer', () => {
    const { result } = renderHook(
      () => useFeatureAtLocation('Competitions', DUBLIN),
      { wrapper: makeFeatureFlagWrapper({ Competitions: true }) }
    )

    expect(result.current).toBe(true)
  })
})

describe('feature flag refresh', () => {
  it('given the flag queries, when their options are read, then they refetch on focus and every 60 seconds', () => {
    expect(featureFlagQueryOptions()).toMatchObject({
      refetchInterval: FEATURE_FLAG_REFRESH_MS,
      refetchOnWindowFocus: true,
      staleTime: 0,
    })
    expect(featureLocationsQueryOptions()).toMatchObject({
      refetchInterval: FEATURE_FLAG_REFRESH_MS,
      refetchOnWindowFocus: true,
      staleTime: 0,
    })
    expect(FEATURE_FLAG_REFRESH_MS).toBe(60_000)
  })
})
