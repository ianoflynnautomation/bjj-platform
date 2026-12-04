import { renderHook } from '@testing-library/react'
import { describe, it, expect } from 'vitest'
import { useNavItems } from '../navigation/use-nav-items'
import { makeFeatureFlagWrapper } from '@/testing/render-utils'
import { paths } from '@/config/paths'
import { RETIRED_NAME_PATTERN } from '@/testing/retired-name'

const ALL_OFF = {
  BjjEireCompetitions: false,
  Merch: false,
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
    { BjjEireCompetitions: false, Merch: false, expected: ['about'] },
    {
      BjjEireCompetitions: true,
      Merch: false,
      expected: ['competitions', 'about'],
    },
    { BjjEireCompetitions: false, Merch: true, expected: ['shop', 'about'] },
    {
      BjjEireCompetitions: true,
      Merch: true,
      expected: ['competitions', 'shop', 'about'],
    },
  ])(
    'given BjjEireCompetitions $BjjEireCompetitions and Merch $Merch, when the nav items are built, then they are $expected, with no Gyms or Events entry',
    ({ expected, ...flags }) => {
      const items = renderNavItems(flags)

      expect(items.map(i => i.id)).toEqual(expected)
      for (const item of items) {
        expect(item.label).not.toMatch(/gyms|events/i)
        expect(item.to).not.toMatch(/\/(gyms|events|stores)/)
      }
    }
  )

  // #5038, #3015: the retired name never comes back.
  it('given every feature is on, when the nav items are built, then no item carries the retired name', () => {
    const items = renderNavItems({ BjjEireCompetitions: true, Merch: true })

    for (const item of items) {
      expect(item.label).not.toMatch(RETIRED_NAME_PATTERN)
      expect(item.to).not.toMatch(RETIRED_NAME_PATTERN)
    }
  })

  it('given every feature is on, when the nav items are built, then each links to its route with the configured label', () => {
    const items = renderNavItems({ BjjEireCompetitions: true, Merch: true })

    const itemMap = Object.fromEntries(items.map(i => [i.id, i]))
    for (const id of ['competitions', 'shop', 'about'] as const) {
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
