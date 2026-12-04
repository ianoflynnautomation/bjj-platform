import { describe, it, expect } from 'vitest'
import { uiContent } from '@/config/ui-content'
import { paths } from '@/config/paths'

// The section is called Shop. The strings that name it must say Shop.
const SECTION_NAMED_STORES = /\bStores\b/

describe('Shop section name', () => {
  // #4005
  it('given the Shop route, when its path and label are read, then it is /shop labelled Shop', () => {
    expect(paths.shop.path).toBe('/shop')
    expect(paths.shop.getHref()).toBe('/shop')
    expect(paths.shop.label).toBe('Shop')
  })

  // #4005
  it.each([
    ['document title', uiContent.shop.documentTitle],
    ['page title', uiContent.shop.pageTitle.all],
  ])(
    'given the Shop %s, when it is read, then it says Shop and does not call the section Stores',
    (_, text) => {
      expect(text).toMatch(/\bShop\b/)
      expect(text).not.toMatch(SECTION_NAMED_STORES)
    }
  )

  // #4005: the nav and footer labels come from paths.
  it('given every SPA path, when it is read, then no label says Stores', () => {
    for (const path of Object.values(paths)) {
      expect(path.label).not.toMatch(/stores/i)
    }
  })
})
