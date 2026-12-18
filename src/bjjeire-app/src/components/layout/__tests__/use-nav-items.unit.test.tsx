import { renderHook } from '@testing-library/react'
import { describe, it, expect } from 'vitest'
import { useNavItems } from '../navigation/use-nav-items'
import { makeFeatureFlagWrapper } from '@/testing/render-utils'
import { paths } from '@/config/paths'
import { RETIRED_NAME_PATTERN } from '@/testing/retired-name'

const ALL_OFF = {
  Competitions: false,
  Merch: false,
  Booking: false,
}

function renderNavItems(
  flags: Partial<typeof ALL_OFF>
): ReturnType<typeof useNavItems> {
  const { result } = renderHook(() => useNavItems(), {
    wrapper: makeFeatureFlagWrapper({ ...ALL_OFF, ...flags }),
  })
  return result.current
}

describe('useNavItems', () => {
  // #9001
  it.each([
    { Competitions: false, Merch: false, expected: [] },
    {
      Competitions: true,
      Merch: false,
      expected: ['competitions'],
    },
    { Competitions: false, Merch: true, expected: ['shop'] },
    {
      Competitions: true,
      Merch: true,
      expected: ['competitions', 'shop'],
    },
  ])(
    'given Competitions $Competitions and Merch $Merch, when the nav items are built, then they are $expected, with no Gyms or Events entry',
    ({ expected, ...flags }) => {
      const items = renderNavItems(flags)

      expect(items.map(i => i.id)).toEqual(expected)
      for (const item of items) {
        expect(item.label).not.toMatch(/gyms|events/i)
        expect(item.to).not.toMatch(/\/(gyms|events|stores)/)
      }
    }
  )

  // #9244: a visitor reaches the trial page from the site navigation while Booking is on.
  it.each([
    { Booking: false, expected: [] },
    { Booking: true, expected: ['trial'] },
  ])(
    'given Booking $Booking, when the nav items are built, then they are $expected',
    ({ expected, Booking }) => {
      const items = renderNavItems({ Booking })

      expect(items.map(i => i.id)).toEqual(expected)
      expect(items.map(i => i.to)).toEqual(
        Booking ? [paths.trial.getHref()] : []
      )
    }
  )

  // #5038, #3015: the retired name never comes back.
  it('given every feature is on, when the nav items are built, then no item carries the retired name', () => {
    const items = renderNavItems({ Competitions: true, Merch: true })

    for (const item of items) {
      expect(item.label).not.toMatch(RETIRED_NAME_PATTERN)
      expect(item.to).not.toMatch(RETIRED_NAME_PATTERN)
    }
  })

  it('given every feature is on, when the nav items are built, then each links to its route with the configured label', () => {
    const items = renderNavItems({ Competitions: true, Merch: true })

    const itemMap = Object.fromEntries(items.map(i => [i.id, i]))
    for (const id of ['competitions', 'shop'] as const) {
      expect(itemMap[id].to).toBe(paths[id].getHref())
      expect(itemMap[id].label).toBe(paths[id].label)
    }
  })

  // #4005
  it('given Merch is on, when the nav items are built, then the entry says Shop, opens /shop and no entry says Stores', () => {
    const items = renderNavItems({ Merch: true })

    const shop = items.find(i => i.id === 'shop')
    expect(shop?.label).toBe('Shop')
    expect(shop?.to).toBe('/shop')
    expect(items.map(i => i.label)).not.toContainEqual(
      expect.stringMatching(/stores/i)
    )
  })
})
