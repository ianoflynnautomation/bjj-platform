import { screen, within } from '@testing-library/react'
import { afterEach, beforeEach, describe, it, expect, vi } from 'vitest'
import { uiContent } from '@/config/ui-content'
import { paths } from '@/config/paths'
import {
  AccountProfileTestIds,
  AccountTabsTestIds,
} from '@/constants/accountDataTestIds'
import {
  createBasicAccount,
  createCompetitorHistory,
} from '@/testing/factories/account.factory'
import {
  renderProfilePage,
  seedOwnHistory,
  seedOwnProfile,
} from '@/features/account/testing/account-test-helpers'

const { accountMsal } = vi.hoisted(() => ({
  accountMsal: {
    initialize: vi.fn(() => Promise.resolve()),
    getAllAccounts: vi.fn<() => object[]>(() => [{ username: 'aoife' }]),
    acquireTokenSilent: vi.fn(() =>
      Promise.resolve({ accessToken: 'account-token' })
    ),
    loginPopup: vi.fn(() => Promise.resolve({})),
    logoutPopup: vi.fn(() => Promise.resolve()),
    clearCache: vi.fn(() => Promise.resolve()),
  },
}))

vi.mock('@/lib/account-msal-config', () => ({
  accountMsalInstance: accountMsal,
  accountLoginRequest: { scopes: ['access_as_account'] },
}))

const { tabs, profile } = uiContent.account

beforeEach(() => {
  accountMsal.getAllAccounts.mockReturnValue([{ username: 'aoife' }])
  seedOwnProfile(createBasicAccount())
  seedOwnHistory(createCompetitorHistory())
})

afterEach(() => {
  vi.clearAllMocks()
})

describe('The account (#7002)', () => {
  it.each([
    {
      flags: { BjjEireCompetitions: true },
      signUps: true,
      orders: false,
    },
    { flags: { Merch: true }, signUps: false, orders: true },
    {
      flags: { BjjEireCompetitions: true, Merch: true },
      signUps: true,
      orders: true,
    },
  ])(
    'given $flags, when the holder opens their account, then Details shows, Sign-ups only with competitions and Orders only with merch',
    async ({ flags, signUps, orders }) => {
      renderProfilePage(flags)

      const nav = await screen.findByTestId(AccountTabsTestIds.ROOT)
      expect(nav).toHaveAccessibleName(tabs.label)
      expect(
        within(nav).getByRole('link', { name: tabs.details })
      ).toHaveAttribute('href', paths.accountProfile.getHref())
      expect(
        within(nav).queryByRole('link', { name: tabs.signUps }) !== null
      ).toBe(signUps)
      expect(
        within(nav).queryByRole('link', { name: tabs.orders }) !== null
      ).toBe(orders)
      if (orders) {
        expect(
          within(nav).getByRole('link', { name: tabs.orders })
        ).toHaveAttribute('href', paths.accountOrders.getHref())
      }
      expect(
        await screen.findByRole('heading', { name: profile.heading })
      ).toBeInTheDocument()
    }
  )

  it('given only merch is on, when a shopper opens their account, then nothing about competitions is shown and no visible text says competitor account', async () => {
    renderProfilePage({ Merch: true })

    expect(
      await screen.findByRole('heading', { name: profile.heading })
    ).toBeInTheDocument()
    expect(
      screen.queryByTestId(AccountProfileTestIds.HISTORY)
    ).not.toBeInTheDocument()
    expect(
      screen.queryByTestId(AccountProfileTestIds.COMPETITOR_DETAILS_LATER)
    ).not.toBeInTheDocument()
    expect(document.body.textContent?.toLowerCase()).not.toContain(
      'competitor account'
    )
    expect(document.title.toLowerCase()).not.toContain('competitor')
  })

  it('given the holder is signed out, when they open their account, then the sign-in does not call it a competitor account', async () => {
    accountMsal.getAllAccounts.mockReturnValue([])
    renderProfilePage({ Merch: true })

    expect(
      await screen.findByRole('button', {
        name: uiContent.account.signIn.button,
      })
    ).toBeInTheDocument()
    expect(document.body.textContent?.toLowerCase()).not.toContain('competitor')
  })
})

describe('Sign-in by email code (#7016)', () => {
  // #7016, FR-009
  it('given a signed-out visitor, when they open their account, then the sign-in explains the email code and never asks for a password', async () => {
    accountMsal.getAllAccounts.mockReturnValue([])
    renderProfilePage({ Merch: true })

    const button = await screen.findByRole('button', {
      name: uiContent.account.signIn.button,
    })
    expect(
      screen.getByText(uiContent.account.signIn.message)
    ).toBeInTheDocument()
    expect(uiContent.account.signIn.message.toLowerCase()).toContain('code')
    expect(document.querySelector('input[type="password"]')).toBeNull()
    expect(button).toBeEnabled()
  })

  // #7016: one step signs in or creates the account, in the account tenant.
  it('given a visitor with no account, when they sign in, then the account tenant is asked and they are asked for their name to finish the account', async () => {
    accountMsal.getAllAccounts.mockReturnValue([])
    accountMsal.loginPopup.mockImplementationOnce(() => {
      accountMsal.getAllAccounts.mockReturnValue([{ username: 'new' }])
      return Promise.resolve({})
    })
    seedOwnProfile(null)
    const { user } = renderProfilePage({ Merch: true })

    await user.click(
      await screen.findByRole('button', {
        name: uiContent.account.signIn.button,
      })
    )

    expect(accountMsal.loginPopup).toHaveBeenCalledWith({
      scopes: ['access_as_account'],
    })
    expect(
      await screen.findByRole('heading', { name: profile.createHeading })
    ).toBeInTheDocument()
  })
})
