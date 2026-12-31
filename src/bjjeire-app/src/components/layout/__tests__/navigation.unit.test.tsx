import { act, screen } from '@testing-library/react'
import { afterEach, describe, it, expect, vi } from 'vitest'
import Navigation from '../navigation'
import { NavigationTestIds } from '@/constants/commonDataTestIds'
import { AccountNavTestIds } from '@/constants/accountDataTestIds'
import { AdminTestIds } from '@/constants/adminDataTestIds'
import { LOCAL_ACCOUNT_SESSION_KEY } from '@/lib/account-auth'
import {
  signInLocally,
  signOutAdmin,
  STAFF_SIGNED_IN_COOKIE,
} from '@/lib/staff-auth'
import { BasketTestIds } from '@/constants/merchDataTestIds'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { createStaffSession } from '@/testing/factories/staff.factory'
import { renderWithProviders } from '@/testing/render-utils'

// Navigation renders the theme toggle, whose useTheme hook reads localStorage.
vi.stubGlobal('localStorage', {
  getItem: vi.fn().mockReturnValue(null),
  setItem: vi.fn(),
  removeItem: vi.fn(),
})

// The staff sign-in goes through the API (ADR-0024); this unit test has no MSW, so fetch answers here.
vi.stubGlobal(
  'fetch',
  vi.fn((_url: string, init?: RequestInit) =>
    Promise.resolve(
      init?.method === 'DELETE'
        ? new Response(null, { status: 204 })
        : Response.json(createStaffSession())
    )
  )
)

const SESSION = JSON.stringify({
  accessToken: 'token',
  expiresAt: '2999-01-01T00:00:00Z',
})

/** A staff member signs in; the session store announces it to the header. */
async function organiserSignsIn(): Promise<void> {
  await act(async () => {
    await signInLocally('')
  })
}

// Both flags enabled so the nav has Competitions and Shop links to interact with.
const featureFlags = { Competitions: true, Merch: true }
const BOTH_OFF = { Competitions: false, Merch: false }

describe('Navigation', () => {
  describe('Admin link', () => {
    afterEach(async () => {
      await act(async () => {
        await signOutAdmin()
      })
      sessionStorage.clear()
    })

    // #8002
    it('given a visitor, when the nav renders, then there is no Admin link', () => {
      renderWithProviders(<Navigation />, {
        featureFlags: {
          ...featureFlags,
          Competitions: true,
          Merch: true,
        },
      })

      expect(
        screen.queryByTestId(AdminTestIds.HEADER_LINK)
      ).not.toBeInTheDocument()
    })

    // #8002
    it('given the organiser signs in, when the nav shows, then an Admin link leads to /admin, and it goes when they sign out', async () => {
      renderWithProviders(<Navigation />, {
        featureFlags: { ...featureFlags, Merch: true },
      })

      await organiserSignsIn()

      const link = screen.getByRole('link', {
        name: uiContent.admin.headerLink,
      })
      expect(link).toHaveAttribute('href', paths.admin.getHref())
      expect(link).toHaveAttribute('data-testid', AdminTestIds.HEADER_LINK)

      await act(async () => {
        await signOutAdmin()
      })

      expect(
        screen.queryByTestId(AdminTestIds.HEADER_LINK)
      ).not.toBeInTheDocument()
    })

    // #8002: a reload empties the page's memory; the marker cookie outlives it, and nothing is asked of the API.
    it('given a sign-in from before a reload, when the nav renders, then there is an Admin link and no request is made', () => {
      document.cookie = `${STAFF_SIGNED_IN_COOKIE}=1; Path=/`
      vi.mocked(fetch).mockClear()

      renderWithProviders(<Navigation />, { featureFlags })

      expect(screen.getByTestId(AdminTestIds.HEADER_LINK)).toHaveAttribute(
        'href',
        paths.admin.getHref()
      )
      expect(fetch).not.toHaveBeenCalled()
      document.cookie = `${STAFF_SIGNED_IN_COOKIE}=; Max-Age=0; Path=/`
    })

    // #8002: an account holder's sign-in is not the organiser's.
    it('given an account holder signed in to their own account, when the nav renders, then there is an account link and no Admin link', () => {
      sessionStorage.setItem(LOCAL_ACCOUNT_SESSION_KEY, SESSION)
      renderWithProviders(<Navigation />, {
        featureFlags: { ...featureFlags, Competitions: true },
      })

      expect(
        screen.getByTestId(AccountNavTestIds.ACCOUNT_LINK)
      ).toBeInTheDocument()
      expect(
        screen.queryByTestId(AdminTestIds.HEADER_LINK)
      ).not.toBeInTheDocument()
      sessionStorage.clear()
    })

    // #8002: on a phone the bar has no room for the link, so the menu carries it, as it does the basket.
    it('given the organiser is signed in, when the phone menu opens, then it lists Admin leading to /admin', async () => {
      const { user } = renderWithProviders(<Navigation />, {
        featureFlags: { ...featureFlags, Merch: true },
      })
      await organiserSignsIn()

      await user.click(screen.getByTestId(NavigationTestIds.MOBILE_TOGGLE))

      const menuLink = screen.getByTestId(AdminTestIds.MENU_LINK)
      expect(menuLink).toHaveAttribute('href', paths.admin.getHref())
      expect(menuLink).toHaveAccessibleName(uiContent.admin.headerLink)
    })

    // #8002
    it('given a visitor, when the phone menu opens, then it does not list Admin', async () => {
      const { user } = renderWithProviders(<Navigation />, {
        featureFlags: { ...featureFlags, Merch: true },
      })

      await user.click(screen.getByTestId(NavigationTestIds.MOBILE_TOGGLE))

      expect(
        screen.queryByTestId(AdminTestIds.MENU_LINK)
      ).not.toBeInTheDocument()
    })

    // #8002, #8001: no admin area, so no entry to it, while both parts are off.
    it('given the organiser is signed in but both parts are off, when the nav renders, then there is no Admin link', async () => {
      renderWithProviders(<Navigation />, { featureFlags: BOTH_OFF })

      await organiserSignsIn()

      expect(
        screen.queryByTestId(AdminTestIds.HEADER_LINK)
      ).not.toBeInTheDocument()
    })
  })

  describe('Account entry point', () => {
    // #7001 (was #5038): one entry point while either feature that uses accounts is on, none while both are off.
    it('given Competitions and Merch are both off, when the nav renders, then there is no account link', () => {
      renderWithProviders(<Navigation />, { featureFlags: BOTH_OFF })

      expect(
        screen.queryByTestId(AccountNavTestIds.ACCOUNT_LINK)
      ).not.toBeInTheDocument()
    })

    it.each([
      { Competitions: true },
      { Merch: true },
      { Competitions: true, Merch: true },
    ])(
      'given %o, when the nav renders, then one account link leads to the account',
      flags => {
        renderWithProviders(<Navigation />, {
          featureFlags: { ...featureFlags, ...flags },
        })

        const links = screen.getAllByTestId(AccountNavTestIds.ACCOUNT_LINK)
        expect(links).toHaveLength(1)
        expect(links[0]).toHaveAttribute('href', paths.accountProfile.getHref())
        expect(links[0]).toHaveAccessibleName(uiContent.account.accountLink)
      }
    )
  })

  describe('Basket', () => {
    // #6026: no basket while merch is off.
    it('given the Merch flag is off, when the nav renders and the menu opens, then there is no basket link', async () => {
      const { user } = renderWithProviders(<Navigation />, {
        featureFlags: BOTH_OFF,
      })

      await user.click(screen.getByTestId(NavigationTestIds.MOBILE_TOGGLE))

      expect(screen.queryByTestId(BasketTestIds.BADGE)).not.toBeInTheDocument()
      expect(
        screen.queryByTestId(BasketTestIds.MENU_LINK)
      ).not.toBeInTheDocument()
    })

    it('given the Merch flag is on, when the nav renders, then the basket leads to the basket page', () => {
      renderWithProviders(<Navigation />, {
        featureFlags: { ...featureFlags, Merch: true },
      })

      expect(screen.getByTestId(BasketTestIds.BADGE)).toHaveAttribute(
        'href',
        paths.basket.getHref()
      )
    })
  })

  // #9196
  describe('Theme switch', () => {
    it('given light, when the visitor presses the header theme control, then it is named for the theme it switches to, and back', async () => {
      const { user } = renderWithProviders(<Navigation />, { featureFlags })

      await user.click(
        screen.getByRole('button', {
          name: uiContent.navigation.switchToDark,
        })
      )
      const toLight = screen.getByRole('button', {
        name: uiContent.navigation.switchToLight,
      })
      await user.click(toLight)

      expect(toLight).toHaveAccessibleName(uiContent.navigation.switchToDark)
      expect(
        screen.queryByRole('button', { name: /competition/i })
      ).not.toBeInTheDocument()
    })

    it('given focus on the header theme control, when the visitor presses Enter, then it switches the theme', async () => {
      const { user } = renderWithProviders(<Navigation />, { featureFlags })
      screen
        .getByRole('button', { name: uiContent.navigation.switchToDark })
        .focus()

      await user.keyboard('{Enter}')

      expect(
        screen.getByRole('button', {
          name: uiContent.navigation.switchToLight,
        })
      ).toHaveFocus()
    })

    // On the narrowest phones the bar has no room for the theme toggle, so the menu carries it too.
    it('given the menu is open, when the theme switch in it is pressed, then both switches offer the way back', async () => {
      const { user } = renderWithProviders(<Navigation />, { featureFlags })
      await user.click(screen.getByTestId(NavigationTestIds.MOBILE_TOGGLE))

      await user.click(
        screen.getByTestId(NavigationTestIds.MOBILE_THEME_TOGGLE)
      )

      expect(
        screen.getByTestId(NavigationTestIds.MOBILE_THEME_TOGGLE)
      ).toHaveAccessibleName(uiContent.navigation.switchToLight)
      expect(
        screen.getAllByRole('button', {
          name: uiContent.navigation.switchToLight,
        })
      ).toHaveLength(2)
      expect(
        screen.getByTestId(NavigationTestIds.MOBILE_PANEL)
      ).toBeInTheDocument()
    })
  })

  // #9192
  // #9192 as amended 2026-12-12: the Bitcoin Support button belonged to the old design.
  describe('Support', () => {
    it('given the header, when it renders, then there is no Support button and no donation dialog', () => {
      renderWithProviders(<Navigation />, { featureFlags })

      expect(
        screen.queryByRole('button', { name: /support/i })
      ).not.toBeInTheDocument()
      expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
    })
  })

  describe('Mobile menu toggle', () => {
    it('given a closed menu, when the nav renders, then the toggle is collapsed and no panel is in the DOM', () => {
      renderWithProviders(<Navigation />, { featureFlags })

      expect(
        screen.getByTestId(NavigationTestIds.MOBILE_TOGGLE)
      ).toHaveAttribute('aria-expanded', 'false')
      expect(
        screen.queryByTestId(NavigationTestIds.MOBILE_PANEL)
      ).not.toBeInTheDocument()
    })

    it('given a closed menu, when the toggle is clicked, then the toggle expands and the panel appears', async () => {
      const { user } = renderWithProviders(<Navigation />, { featureFlags })

      await user.click(screen.getByTestId(NavigationTestIds.MOBILE_TOGGLE))

      expect(
        screen.getByTestId(NavigationTestIds.MOBILE_TOGGLE)
      ).toHaveAttribute('aria-expanded', 'true')
      expect(
        screen.getByTestId(NavigationTestIds.MOBILE_PANEL)
      ).toBeInTheDocument()
    })

    it('given an open menu, when the toggle is clicked again, then the menu collapses and the panel is removed', async () => {
      const { user } = renderWithProviders(<Navigation />, { featureFlags })

      const toggle = screen.getByTestId(NavigationTestIds.MOBILE_TOGGLE)
      await user.click(toggle)
      await user.click(toggle)

      expect(toggle).toHaveAttribute('aria-expanded', 'false')
      expect(
        screen.queryByTestId(NavigationTestIds.MOBILE_PANEL)
      ).not.toBeInTheDocument()
    })

    it('given an open menu, when a nav link is clicked, then the panel closes', async () => {
      const { user } = renderWithProviders(<Navigation />, { featureFlags })

      await user.click(screen.getByTestId(NavigationTestIds.MOBILE_TOGGLE))
      const mobileLinks = screen.getAllByTestId(NavigationTestIds.MOBILE_LINK)
      await user.click(mobileLinks[0])

      expect(
        screen.queryByTestId(NavigationTestIds.MOBILE_PANEL)
      ).not.toBeInTheDocument()
      expect(
        screen.getByTestId(NavigationTestIds.MOBILE_TOGGLE)
      ).toHaveAttribute('aria-expanded', 'false')
    })

    it('given an open menu, when Escape is pressed, then the panel closes', async () => {
      const { user } = renderWithProviders(<Navigation />, { featureFlags })

      await user.click(screen.getByTestId(NavigationTestIds.MOBILE_TOGGLE))
      expect(
        screen.getByRole('button', {
          name: uiContent.navigation.closeMobileMenuLabel,
        })
      ).toHaveAttribute('aria-expanded', 'true')

      await user.keyboard('{Escape}')

      expect(
        screen.queryByTestId(NavigationTestIds.MOBILE_PANEL)
      ).not.toBeInTheDocument()
      expect(
        screen.getByRole('button', {
          name: uiContent.navigation.openMobileMenuLabel,
        })
      ).toHaveAttribute('aria-expanded', 'false')
    })
  })
})
