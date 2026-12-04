import { screen } from '@testing-library/react'
import { afterEach, describe, it, expect } from 'vitest'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { DirectoryClosedTestIds } from '@/constants/directoryClosedDataTestIds'
import type { FeatureFlagsMap } from '@/features/feature-flags'
import DirectoryClosedPage from '@/pages/DirectoryClosedPage'
import { renderWithProviders } from '@/testing/render-utils'

const { directoryClosed } = uiContent

function renderClosurePage(flags: FeatureFlagsMap): void {
  renderWithProviders(<DirectoryClosedPage />, {
    initialRoutes: [paths.directoryClosed.path],
    featureFlags: flags,
  })
}

afterEach(() => {
  localStorage.removeItem('bjjeire-theme')
})

describe('DirectoryClosedPage', () => {
  // #9002, #9010
  it('given both features on, when a visitor opens the closure page, then it says the directory has closed and links to Competitions, Shop and About', async () => {
    renderClosurePage({ BjjEireCompetitions: true, Merch: true })

    expect(
      await screen.findByRole('heading', {
        level: 1,
        name: directoryClosed.heading,
      })
    ).toBeInTheDocument()
    expect(screen.getByTestId(DirectoryClosedTestIds.PAGE)).toHaveTextContent(
      directoryClosed.explanation
    )
    expect(
      screen.getByTestId(DirectoryClosedTestIds.COMPETITIONS_LINK)
    ).toHaveAttribute('href', paths.competitions.getHref())
    expect(
      screen.getByTestId(DirectoryClosedTestIds.SHOP_LINK)
    ).toHaveAttribute('href', paths.shop.getHref())
    expect(
      screen.getByTestId(DirectoryClosedTestIds.ABOUT_LINK)
    ).toHaveAttribute('href', paths.about.getHref())
  })

  // #9010: a link to a page that is switched off would be a dead end.
  it.each([
    {
      flags: { BjjEireCompetitions: true, Merch: false },
      shown: DirectoryClosedTestIds.COMPETITIONS_LINK,
      hidden: DirectoryClosedTestIds.SHOP_LINK,
    },
    {
      flags: { BjjEireCompetitions: false, Merch: true },
      shown: DirectoryClosedTestIds.SHOP_LINK,
      hidden: DirectoryClosedTestIds.COMPETITIONS_LINK,
    },
  ])(
    'given $flags, when a visitor opens the closure page, then only the links to pages that are on are shown',
    async ({ flags, shown, hidden }) => {
      renderClosurePage(flags)

      expect(await screen.findByTestId(shown)).toBeInTheDocument()
      expect(screen.queryByTestId(hidden)).not.toBeInTheDocument()
      expect(
        screen.getByTestId(DirectoryClosedTestIds.ABOUT_LINK)
      ).toBeInTheDocument()
    }
  )

  // #9005: search engines are told not to index it.
  it('given the closure page, when it renders, then it is marked not to be indexed', async () => {
    renderClosurePage({ BjjEireCompetitions: true, Merch: true })

    await screen.findByTestId(DirectoryClosedTestIds.PAGE)
    expect(
      document.head
        .querySelector('meta[name="robots"]')
        ?.getAttribute('content')
    ).toBe('noindex')
  })

  // #9010, ADR-0011: readable in every theme, and the page never changes the visitor's theme.
  it.each(['light', 'dark', 'competition'] as const)(
    'given the %s theme is chosen, when a visitor opens the closure page, then it renders and the theme is kept',
    async theme => {
      localStorage.setItem('bjjeire-theme', theme)
      const classes = document.documentElement.className

      renderClosurePage({ BjjEireCompetitions: true, Merch: true })

      expect(
        await screen.findByRole('heading', {
          level: 1,
          name: directoryClosed.heading,
        })
      ).toBeInTheDocument()
      expect(localStorage.getItem('bjjeire-theme')).toBe(theme)
      expect(document.documentElement.className).toBe(classes)
    }
  )
})
