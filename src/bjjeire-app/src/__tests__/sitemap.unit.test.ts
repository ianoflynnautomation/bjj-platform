import { describe, it, expect } from 'vitest'
import sitemap from '../../public/sitemap.xml?raw'

const locations = [...sitemap.matchAll(/<loc>([^<]+)<\/loc>/g)].map(
  ([, loc]) => new URL(loc).pathname
)

describe('sitemap.xml', () => {
  // #9005: live pages only; no retired directory page and not the closure page.
  it('given the site map, when its addresses are read, then it lists exactly the home page, Competitions, Shop and About', () => {
    expect([...locations].sort()).toEqual(
      ['/', '/about', '/competitions', '/shop'].sort()
    )
  })
})
