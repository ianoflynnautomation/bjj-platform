// The site's fonts, as main.tsx loads them: the logo's width, and so the bar's fit, depends on them.
import '@fontsource-variable/hanken-grotesk'
import '@fontsource-variable/archivo/wdth.css'
import { render } from 'vitest-browser-react'
import { page } from 'vitest/browser'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { MemoryRouter } from 'react-router'
import { QueryClientProvider } from '@tanstack/react-query'
import type { ReactElement, ReactNode } from 'react'
import type * as EnvModule from '@/config/env'
import type * as AdminAuthModule from '@/lib/admin-auth'
import { createTestQueryClient } from '@/testing/render-utils'
import { FeatureFlagProvider, resolveFlags } from '@/features/feature-flags'
import { NavigationTestIds } from '@/constants/commonDataTestIds'
import Navigation from '../navigation/navigation'

// The fullest bar there is: the GitHub link shown, and the organiser signed in (#8002).
vi.mock('@/config/env', async importOriginal => {
  const actual = await importOriginal<typeof EnvModule>()
  return {
    env: { ...actual.env, GITHUB_URL: 'https://github.com/example/bjjeire' },
  }
})

vi.mock('@/lib/admin-auth', async importOriginal => ({
  ...(await importOriginal<typeof AdminAuthModule>()),
  isAdminSignedIn: (): boolean => true,
}))

const EVERY_FLAG = resolveFlags([
  {
    BjjEvents: true,
    Gyms: true,
    Competitions: true,
    Stores: true,
    BjjEireCompetitions: true,
    Merch: true,
  },
])

function Wrapper({ children }: { children: ReactNode }): ReactElement {
  return (
    <QueryClientProvider client={createTestQueryClient()}>
      <FeatureFlagProvider flags={EVERY_FLAG}>
        <MemoryRouter initialEntries={['/about']}>{children}</MemoryRouter>
      </FeatureFlagProvider>
    </QueryClientProvider>
  )
}

/** The logo and every control the bar shows, by name, with where it is drawn. */
function barItems(): { name: string; box: DOMRect }[] {
  const bar = page.getByTestId(NavigationTestIds.ROOT).element()
  return [...bar.querySelectorAll<HTMLElement>('a, button')]
    .filter(item => !item.closest('#mobile-menu-panel'))
    .map(item => ({
      name:
        item.getAttribute('aria-label') ??
        item.dataset.testid ??
        item.textContent.trim(),
      box: item.getBoundingClientRect(),
    }))
    .filter(({ box }) => box.width > 0 && box.height > 0)
}

function overlaps(a: DOMRect, b: DOMRect): boolean {
  return (
    a.left < b.right && b.left < a.right && a.top < b.bottom && b.top < a.bottom
  )
}

afterEach(async () => {
  await page.viewport(1280, 800)
})

describe('Navigation fits the bar (browser)', () => {
  // #8002: QA found the Admin link on top of the logo and the page scrolling sideways on phones and tablets,
  // and the account icon on top of the logo at 320px. Only a real layout shows either.
  it.each([320, 359, 414, 768, 1023, 1024, 1280])(
    'given every feature on and the organiser signed in, when the header is %ipx wide, then nothing in it overlaps and the page does not scroll sideways',
    async width => {
      await page.viewport(width, 800)
      await render(<Navigation />, { wrapper: Wrapper })
      await expect
        .element(page.getByTestId(NavigationTestIds.LOGO_LINK))
        .toBeVisible()
      await document.fonts.ready

      const root = document.documentElement
      expect(root.scrollWidth).toBeLessThanOrEqual(root.clientWidth)
      const items = barItems()
      const clashes = items.flatMap((item, index) =>
        items
          .slice(index + 1)
          .filter(other => overlaps(item.box, other.box))
          .map(other => `${item.name} overlaps ${other.name}`)
      )
      expect(clashes).toEqual([])
    }
  )
})
