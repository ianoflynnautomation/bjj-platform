import { screen, waitFor, within } from '@testing-library/react'
import { afterEach, beforeEach, describe, it, expect, vi } from 'vitest'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { AdminTestIds } from '@/constants/adminDataTestIds'
import { formatEntryFee } from '@/features/competitions/utils/competition-format'
import {
  ALL_OFF,
  BOTH_ON,
  COMPETITION_SUMMARY_API,
  LAZY_PAGE,
  ORDER_SUMMARY_API,
  renderAdminRoute,
  seedCompetitionSummary,
  seedOrderSummary,
  seedSignUpsAwaitingPayment,
  seedSummaryError,
} from '@/features/admin/testing/admin-test-helpers'
import {
  seedAdminCompetition,
  seedAdminCompetitions,
} from '@/features/competition-admin/testing/competition-admin-test-helpers'
import {
  seedAdminOrders,
  seedAdminProduct,
  seedAdminProducts,
} from '@/features/merch-admin/testing/merch-admin-test-helpers'
import {
  createCompetition,
  createCompetitionSummary,
} from '@/testing/factories/competition.factory'
import { createOrderAdminSummary } from '@/testing/factories/order.factory'
import { server } from '@/testing/msw/server'
import { http, HttpResponse } from 'msw'
import { API_ROUTES } from '@/config/api-routes'
import { testApiUrl } from '@/testing/seed-helpers'
import { ORGANISER_SIGNED_OUT_KEY } from '@/lib/admin-auth'
import {
  createAdminProduct,
  createPaginatedProducts,
} from '@/testing/factories/product.factory'
import {
  createAdminRegistration,
  createCompetitionAdminSummary,
} from '@/testing/factories/registration.factory'

const { mockMsal, mockAccountMsal } = vi.hoisted(() => ({
  mockMsal: {
    initialize: vi.fn<() => Promise<void>>(() => Promise.resolve()),
    getAllAccounts: vi.fn<() => object[]>(() => []),
    acquireTokenSilent: vi.fn(() =>
      Promise.resolve({ accessToken: 'organiser-token' })
    ),
    loginPopup: vi.fn<() => Promise<object>>(),
    ssoSilent: vi.fn<() => Promise<object>>(),
    logoutPopup: vi.fn<() => Promise<void>>(),
  },
  mockAccountMsal: {
    initialize: vi.fn<() => Promise<void>>(() => Promise.resolve()),
    getAllAccounts: vi.fn<() => object[]>(() => []),
    acquireTokenSilent: vi.fn(() =>
      Promise.resolve({ accessToken: 'account-token' })
    ),
  },
}))

vi.mock('@/lib/msal-config', () => ({
  msalInstance: mockMsal,
  loginRequest: { scopes: ['access_as_writer'] },
}))

vi.mock('@/lib/account-msal-config', () => ({
  accountMsalInstance: mockAccountMsal,
  accountLoginRequest: { scopes: ['access_as_account'] },
}))

const copy = uiContent.admin
const { counts } = copy.overview
const SIGN_IN_HEADING = uiContent.competitionAdmin.signIn.heading
const ORGANISER = [{ username: 'owner@bjjeire.test' }]

function signedIn(): void {
  mockMsal.getAllAccounts.mockReturnValue(ORGANISER)
}

/** The page was reloaded, but Entra still holds the organiser's session. */
function stillSignedInToMicrosoft(): void {
  mockMsal.ssoSilent.mockImplementation(() => {
    signedIn()
    return Promise.resolve({})
  })
}

function countCard(label: string): HTMLElement {
  const card = screen
    .getAllByTestId(AdminTestIds.COUNT)
    .find(candidate => within(candidate).queryByRole('link', { name: label }))
  if (!card) {
    throw new Error(`No count for ${label}`)
  }
  return card
}

async function overview(): Promise<HTMLElement> {
  return screen.findByTestId(AdminTestIds.OVERVIEW, {}, LAZY_PAGE)
}

beforeEach(() => {
  localStorage.removeItem(ORGANISER_SIGNED_OUT_KEY)
  mockMsal.getAllAccounts.mockReturnValue([])
  // A fresh page with no Microsoft session to find: Entra answers login_required.
  mockMsal.ssoSilent.mockRejectedValue(new Error('login_required'))
  mockAccountMsal.getAllAccounts.mockReturnValue([])
  mockMsal.loginPopup.mockImplementation(() => {
    signedIn()
    return Promise.resolve({})
  })
  mockMsal.logoutPopup.mockImplementation(() => {
    mockMsal.getAllAccounts.mockReturnValue([])
    return Promise.resolve()
  })
})

afterEach(() => {
  vi.clearAllMocks()
})

describe('AdminPage: one admin area', () => {
  // #8001
  it('given nobody is signed in, when the organiser opens /admin, then they are asked for the organiser sign-in and no count is requested', async () => {
    const shop = seedOrderSummary(createOrderAdminSummary())
    const competitions = seedCompetitionSummary(createCompetitionAdminSummary())

    renderAdminRoute(paths.admin.path)

    expect(
      await screen.findByRole('heading', { name: SIGN_IN_HEADING }, LAZY_PAGE)
    ).toBeInTheDocument()
    expect(screen.getByText(copy.signInMessage)).toBeInTheDocument()
    expect(screen.queryByTestId(AdminTestIds.OVERVIEW)).not.toBeInTheDocument()
    expect(shop.urls).toHaveLength(0)
    expect(competitions.urls).toHaveLength(0)
  })

  // #8001
  it('given both parts are on, when the organiser signs in once, then the admin area shows a tab for each part, using the organiser token', async () => {
    const shop = seedOrderSummary(createOrderAdminSummary())
    const competitions = seedCompetitionSummary(createCompetitionAdminSummary())
    const { user } = renderAdminRoute(paths.admin.path)

    await user.click(
      await screen.findByRole(
        'button',
        { name: uiContent.competitionAdmin.signIn.button },
        LAZY_PAGE
      )
    )

    await overview()
    const tabs = screen.getByRole('navigation', { name: copy.tabs.label })
    expect(
      within(tabs)
        .getAllByRole('link')
        .map(link => link.textContent)
    ).toEqual([
      copy.tabs.overview,
      copy.tabs.competitions,
      copy.tabs.shop,
      copy.tabs.accounts,
      copy.tabs.locations,
      copy.tabs.dashboard,
    ])
    expect(
      within(tabs).getByRole('link', { name: copy.tabs.overview })
    ).toHaveAttribute('aria-current', 'page')
    expect(mockMsal.loginPopup).toHaveBeenCalledTimes(1)
    await waitFor(() => expect(shop.authorization).toHaveLength(1))
    await waitFor(() => expect(competitions.authorization).toHaveLength(1))
    expect(shop.authorization[0]).toBe('Bearer organiser-token')
    expect(competitions.authorization[0]).toBe('Bearer organiser-token')
  })
})

describe('AdminPage: the overview', () => {
  beforeEach(signedIn)

  // #8003
  it('given both parts are on, when the overview shows, then each count says what it is, how many, and links to the list filtered to exactly it', async () => {
    seedOrderSummary(
      createOrderAdminSummary({ awaitingDispatch: 3, unsettledRefunds: 1 })
    )
    seedCompetitionSummary(
      createCompetitionAdminSummary({
        openForSignUp: 2,
        awaitingPayment: 4,
      })
    )

    renderAdminRoute(paths.admin.path)
    await overview()

    const expected = [
      [counts.awaitingDispatch, '3', '/admin/shop?tab=orders&status=CONFIRMED'],
      [counts.unsettledRefunds, '1', '/admin/shop?tab=orders&refund=unsettled'],
      [counts.openForSignUp, '2', '/admin/competitions?open=true'],
      [counts.awaitingPayment, '4', '/admin/competitions/awaiting-payment'],
    ] as const
    for (const [label, value, href] of expected) {
      const card = countCard(label)
      expect(
        await within(card).findByTestId(AdminTestIds.COUNT_VALUE)
      ).toHaveTextContent(value)
      expect(within(card).getByRole('link', { name: label })).toHaveAttribute(
        'href',
        href
      )
    }
  })

  // #8003
  it('given nothing needs doing, when the overview shows, then each count still shows, as zero with nothing to do', async () => {
    seedOrderSummary(
      createOrderAdminSummary({ awaitingDispatch: 0, unsettledRefunds: 0 })
    )
    seedCompetitionSummary(
      createCompetitionAdminSummary({
        openForSignUp: 0,
        awaitingPayment: 0,
      })
    )

    renderAdminRoute(paths.admin.path)
    await overview()

    await waitFor(() =>
      expect(screen.getAllByTestId(AdminTestIds.COUNT_VALUE)).toHaveLength(4)
    )
    for (const value of screen.getAllByTestId(AdminTestIds.COUNT_VALUE)) {
      expect(value).toHaveTextContent('0')
    }
    expect(screen.getAllByText(copy.overview.nothingToDo)).toHaveLength(4)
  })

  // #8003
  it("given the shop's counts could not be loaded, when the organiser presses Try again and the shop answers, then its counts show", async () => {
    seedSummaryError(ORDER_SUMMARY_API)
    seedCompetitionSummary(createCompetitionAdminSummary())
    const { user } = renderAdminRoute(paths.admin.path)
    await overview()
    const dispatch = countCard(counts.awaitingDispatch)
    await within(dispatch).findByTestId(AdminTestIds.COUNT_ERROR)
    seedOrderSummary(
      createOrderAdminSummary({ awaitingDispatch: 5, unsettledRefunds: 2 })
    )

    await user.click(
      within(dispatch).getByRole('button', { name: copy.overview.retry })
    )

    expect(
      await within(countCard(counts.awaitingDispatch)).findByTestId(
        AdminTestIds.COUNT_VALUE
      )
    ).toHaveTextContent('5')
    expect(
      within(countCard(counts.unsettledRefunds)).getByTestId(
        AdminTestIds.COUNT_VALUE
      )
    ).toHaveTextContent('2')
    expect(
      screen.queryByTestId(AdminTestIds.COUNT_ERROR)
    ).not.toBeInTheDocument()
  })

  // #8003
  it("given the shop's counts cannot be loaded, when the overview shows, then they say so and the competition counts still show", async () => {
    seedSummaryError(ORDER_SUMMARY_API)
    seedCompetitionSummary(
      createCompetitionAdminSummary({
        openForSignUp: 2,
        awaitingPayment: 4,
      })
    )

    renderAdminRoute(paths.admin.path)
    await overview()

    expect(
      await within(countCard(counts.awaitingDispatch)).findByTestId(
        AdminTestIds.COUNT_ERROR
      )
    ).toHaveTextContent(copy.overview.loadFailed)
    expect(
      within(countCard(counts.unsettledRefunds)).getByTestId(
        AdminTestIds.COUNT_ERROR
      )
    ).toBeInTheDocument()
    expect(
      await within(countCard(counts.openForSignUp)).findByTestId(
        AdminTestIds.COUNT_VALUE
      )
    ).toHaveTextContent('2')
    expect(
      within(countCard(counts.awaitingPayment)).getByTestId(
        AdminTestIds.COUNT_VALUE
      )
    ).toHaveTextContent('4')
  })

  // #8003
  it('given merch is off, when the overview shows, then the shop contributes no count and its summary is never requested', async () => {
    const shop = seedOrderSummary(createOrderAdminSummary())
    seedCompetitionSummary(createCompetitionAdminSummary())

    renderAdminRoute(paths.admin.path, {
      ...ALL_OFF,
      Competitions: true,
    })
    await overview()

    await waitFor(() =>
      expect(screen.getAllByTestId(AdminTestIds.COUNT_VALUE)).toHaveLength(2)
    )
    expect(
      screen.queryByRole('link', { name: counts.awaitingDispatch })
    ).not.toBeInTheDocument()
    expect(
      screen.queryByRole('link', { name: counts.unsettledRefunds })
    ).not.toBeInTheDocument()
    expect(shop.urls).toHaveLength(0)
  })

  // #8003
  it('given BJJ Éire competitions are off, when the overview shows, then competitions contribute no count and their summary is never requested', async () => {
    seedOrderSummary(createOrderAdminSummary())
    const competitions = seedCompetitionSummary(createCompetitionAdminSummary())

    renderAdminRoute(paths.admin.path, { ...ALL_OFF, Merch: true })
    await overview()

    await waitFor(() =>
      expect(screen.getAllByTestId(AdminTestIds.COUNT_VALUE)).toHaveLength(2)
    )
    expect(
      screen.queryByRole('link', { name: counts.openForSignUp })
    ).not.toBeInTheDocument()
    expect(competitions.urls).toHaveLength(0)
  })
})

describe('AdminPage: each count leads to exactly what it counts', () => {
  beforeEach(() => {
    signedIn()
    seedOrderSummary(createOrderAdminSummary())
    seedCompetitionSummary(createCompetitionAdminSummary())
  })

  // #8003
  it('given the overview, when the organiser follows paid orders not yet dispatched, then the orders tab asks for confirmed orders only', async () => {
    const orders = seedAdminOrders([])
    const { user } = renderAdminRoute(paths.admin.path)
    await overview()

    await user.click(
      screen.getByRole('link', { name: counts.awaitingDispatch })
    )

    await waitFor(() => expect(orders.requests).toHaveLength(1), LAZY_PAGE)
    expect(orders.requests[0].get('status')).toBe('CONFIRMED')
    expect(orders.requests[0].getAll('refundStatus')).toEqual([])
  })

  // #8003
  it('given the overview, when the organiser follows refunds pending or failed, then the orders tab asks for exactly those refunds', async () => {
    const orders = seedAdminOrders([])
    const { user } = renderAdminRoute(paths.admin.path)
    await overview()

    await user.click(
      screen.getByRole('link', { name: counts.unsettledRefunds })
    )

    await waitFor(() => expect(orders.requests).toHaveLength(1), LAZY_PAGE)
    expect(orders.requests[0].getAll('refundStatus')).toEqual([
      'PENDING',
      'FAILED',
    ])
    expect(orders.requests[0].get('status')).toBeNull()
    expect(
      screen.getByLabelText(uiContent.merchAdmin.orders.refundFilterLabel)
    ).toHaveValue('unsettled')
  })

  // #8003
  it('given the overview, when the organiser follows competitions open for sign-up, then the list asks for those only and says it is filtered', async () => {
    const requested: URL[] = []
    seedAdminCompetitions([createCompetitionSummary({ name: 'Open Cup' })])
    server.events.on('request:start', ({ request }) => {
      requested.push(new URL(request.url))
    })
    const { user } = renderAdminRoute(paths.admin.path)
    await overview()

    await user.click(screen.getByRole('link', { name: counts.openForSignUp }))

    expect(
      await screen.findByTestId(AdminTestIds.OPEN_FILTER_NOTICE, {}, LAZY_PAGE)
    ).toHaveTextContent(copy.openFilter.showing)
    const list = requested.find(url =>
      url.pathname.endsWith(API_ROUTES.competitionsAdmin)
    )
    expect(list?.searchParams.get('openForSignUp')).toBe('true')
    server.events.removeAllListeners()
  })

  // #8003
  // Each row names its competition itself, so no competitions list is read.
  it('given the overview, when the organiser follows sign-ups awaiting payment, then every one across competitions is listed with a link to its competition', async () => {
    const signUps = seedSignUpsAwaitingPayment([
      createAdminRegistration({
        displayName: 'Ciaran Byrne',
        competitionId: 'competition-a',
        competitionName: 'Open Cup',
        status: 'AWAITING_PAYMENT',
        paymentStatus: 'PENDING',
      }),
      createAdminRegistration({
        displayName: 'Niamh Byrne',
        competitionId: 'competition-b',
        status: 'AWAITING_PAYMENT',
        paymentStatus: 'PENDING',
      }),
    ])
    const { user } = renderAdminRoute(paths.admin.path)
    await overview()

    await user.click(screen.getByRole('link', { name: counts.awaitingPayment }))

    const rows = await screen.findAllByTestId(
      AdminTestIds.AWAITING_PAYMENT_ROW,
      {},
      LAZY_PAGE
    )
    expect(rows).toHaveLength(2)
    expect(signUps.urls[0].searchParams.get('status')).toBe('AWAITING_PAYMENT')
    expect(
      await within(rows[0]).findByRole('link', { name: 'Open Cup' })
    ).toHaveAttribute('href', paths.adminCompetition.getHref('competition-a'))
    expect(
      within(rows[1]).getByRole('link', {
        name: copy.awaitingPayment.unknownCompetition,
      })
    ).toHaveAttribute('href', paths.adminCompetition.getHref('competition-b'))
    // The list sits under the Competitions tab.
    expect(
      screen.getByRole('link', { name: copy.tabs.competitions })
    ).toHaveAttribute('aria-current', 'page')
  })

  // #9113
  it('given a sign-up charged in dollars, when the organiser opens awaiting payment, then the fee is shown in dollars', async () => {
    seedSignUpsAwaitingPayment([
      createAdminRegistration({
        displayName: 'Ciaran Byrne',
        amountCents: 4500,
        currency: 'USD',
        status: 'AWAITING_PAYMENT',
        paymentStatus: 'PENDING',
      }),
    ])
    const { user } = renderAdminRoute(paths.admin.path)
    await overview()

    await user.click(screen.getByRole('link', { name: counts.awaitingPayment }))

    const row = await screen.findByTestId(
      AdminTestIds.AWAITING_PAYMENT_ROW,
      {},
      LAZY_PAGE
    )
    expect(row).toHaveTextContent(formatEntryFee(4500, 'USD'))
    expect(row).not.toHaveTextContent(formatEntryFee(4500))
  })
})

describe('AdminPage: one sign-in for every tab', () => {
  beforeEach(() => {
    seedOrderSummary(createOrderAdminSummary())
    seedCompetitionSummary(createCompetitionAdminSummary())
    seedAdminCompetitions([])
    seedAdminProducts([])
  })

  // #8004
  it('given the organiser signed in on the overview, when they move to each tab and back, then they are never asked to sign in again', async () => {
    const { user } = renderAdminRoute(paths.admin.path)
    await user.click(
      await screen.findByRole(
        'button',
        { name: uiContent.competitionAdmin.signIn.button },
        LAZY_PAGE
      )
    )
    await overview()

    await user.click(screen.getByRole('link', { name: copy.tabs.competitions }))
    expect(
      await screen.findByRole(
        'heading',
        { level: 1, name: uiContent.competitionAdmin.listTitle },
        LAZY_PAGE
      )
    ).toBeInTheDocument()
    await user.click(screen.getByRole('link', { name: copy.tabs.shop }))
    expect(
      await screen.findByRole(
        'heading',
        { level: 1, name: uiContent.merchAdmin.listTitle },
        LAZY_PAGE
      )
    ).toBeInTheDocument()
    await user.click(screen.getByRole('link', { name: copy.tabs.overview }))
    await overview()

    expect(mockMsal.loginPopup).toHaveBeenCalledTimes(1)
    expect(
      screen.queryByRole('heading', { name: SIGN_IN_HEADING })
    ).not.toBeInTheDocument()
  })

  // #8004
  it.each([
    paths.adminCompetitions.path,
    paths.adminShop.path,
    paths.adminSignUpsAwaitingPayment.path,
  ])(
    'given the organiser is signed in, when they open a link or bookmark to %s, then it opens inside the admin area without a second sign-in',
    async route => {
      signedIn()
      seedSignUpsAwaitingPayment([])

      renderAdminRoute(route)

      expect(
        await screen.findByTestId(AdminTestIds.ROOT, {}, LAZY_PAGE)
      ).toBeInTheDocument()
      expect(
        screen.queryByRole('heading', { name: SIGN_IN_HEADING })
      ).not.toBeInTheDocument()
      expect(mockMsal.loginPopup).not.toHaveBeenCalled()
    }
  )

  // #8004: tokens stay in memory, so a bookmark is a fresh page; Entra's own session signs it in silently.
  it.each([
    paths.admin.path,
    paths.adminCompetitions.path,
    paths.adminShop.path,
  ])(
    'given the organiser is still signed in to Microsoft, when a bookmark to %s opens a fresh page, then it opens without the sign-in',
    async route => {
      stillSignedInToMicrosoft()

      renderAdminRoute(route)

      expect(
        await screen.findByTestId(AdminTestIds.ROOT, {}, LAZY_PAGE)
      ).toBeInTheDocument()
      expect(
        screen.queryByRole('heading', { name: SIGN_IN_HEADING })
      ).not.toBeInTheDocument()
      expect(mockMsal.ssoSilent).toHaveBeenCalledWith({
        scopes: ['access_as_writer'],
      })
      expect(mockMsal.loginPopup).not.toHaveBeenCalled()
    }
  )

  // #8004, #8001: a detail page sits under its tab, and a bookmark to it opens a fresh page without a second sign-in.
  it.each([
    {
      page: 'competition',
      name: 'Bookmarked Cup',
      route: paths.adminCompetition.getHref('competition-1'),
      tab: copy.tabs.competitions,
      seed: (): void => {
        seedAdminCompetition(
          createCompetition({
            id: 'competition-1',
            name: 'Bookmarked Cup',
          })
        )
      },
    },
    {
      page: 'product',
      name: 'Bookmarked Rashguard',
      route: paths.adminShopProduct.getHref('product-1'),
      tab: copy.tabs.shop,
      seed: (): void => {
        seedAdminProduct(
          createAdminProduct({ id: 'product-1', name: 'Bookmarked Rashguard' })
        )
      },
    },
  ])(
    'given the organiser is still signed in to Microsoft, when a bookmark to a $page detail page opens a fresh page, then it opens under its tab without the sign-in',
    async ({ route, tab, name, seed }) => {
      stillSignedInToMicrosoft()
      seed()

      renderAdminRoute(route)

      expect(
        await screen.findByDisplayValue(name, {}, LAZY_PAGE)
      ).toBeInTheDocument()
      expect(screen.getByRole('link', { name: tab })).toHaveAttribute(
        'aria-current',
        'page'
      )
      expect(
        screen.queryByRole('heading', { name: SIGN_IN_HEADING })
      ).not.toBeInTheDocument()
      expect(mockMsal.loginPopup).not.toHaveBeenCalled()
    }
  )

  // #8004
  it('given the browser cannot confirm a Microsoft session silently, when a bookmark to the shop tab opens, then it asks for the sign-in and one sign-in opens it', async () => {
    const { user } = renderAdminRoute(paths.adminShop.path)

    await user.click(
      await screen.findByRole(
        'button',
        { name: uiContent.competitionAdmin.signIn.button },
        LAZY_PAGE
      )
    )

    expect(
      await screen.findByRole(
        'heading',
        { level: 1, name: uiContent.merchAdmin.listTitle },
        LAZY_PAGE
      )
    ).toBeInTheDocument()
    expect(mockMsal.ssoSilent).toHaveBeenCalledTimes(1)
    expect(mockMsal.loginPopup).toHaveBeenCalledTimes(1)
  })

  // #8004
  it('given the organiser is signed in, when they sign out from the admin area, then it asks for the sign-in again and so does every other tab', async () => {
    signedIn()
    const { user } = renderAdminRoute(paths.admin.path)
    await overview()

    await user.click(screen.getByRole('button', { name: copy.signOut }))

    expect(
      await screen.findByRole('heading', { name: SIGN_IN_HEADING })
    ).toBeInTheDocument()
    expect(mockMsal.logoutPopup).toHaveBeenCalledTimes(1)
    expect(screen.queryByTestId(AdminTestIds.OVERVIEW)).not.toBeInTheDocument()
  })

  // #8004
  it.each([paths.adminCompetitions.path, paths.adminShop.path])(
    'given the organiser signed out, when %s opens, then it asks for the sign-in again and does not sign them back in silently',
    async route => {
      signedIn()
      stillSignedInToMicrosoft()
      const { user } = renderAdminRoute(paths.admin.path)
      await overview()
      await user.click(screen.getByRole('button', { name: copy.signOut }))
      await screen.findByRole('heading', { name: SIGN_IN_HEADING })

      renderAdminRoute(route)

      await waitFor(() =>
        expect(
          screen.getAllByRole('heading', { name: SIGN_IN_HEADING })
        ).toHaveLength(2)
      )
      expect(mockMsal.ssoSilent).not.toHaveBeenCalled()
    }
  )

  // #8004: a new browser tab shares no sessionStorage and no MSAL memory, only the browser's storage.
  it('given the organiser signed out, when they open the admin area in a new browser tab while Microsoft still holds their session, then it asks for the sign-in and does not sign them back in', async () => {
    signedIn()
    stillSignedInToMicrosoft()
    const { user, unmount } = renderAdminRoute(paths.admin.path)
    await overview()
    await user.click(screen.getByRole('button', { name: copy.signOut }))
    await screen.findByRole('heading', { name: SIGN_IN_HEADING })
    unmount()
    sessionStorage.clear()

    renderAdminRoute(paths.adminShop.path)

    expect(
      await screen.findByRole('heading', { name: SIGN_IN_HEADING }, LAZY_PAGE)
    ).toBeInTheDocument()
    expect(mockMsal.ssoSilent).not.toHaveBeenCalled()
  })

  // #8004
  it('given the sign-out fails while the organiser is still signed in, when they sign out, then the area stays open, says so, and lets them try again', async () => {
    signedIn()
    mockMsal.logoutPopup.mockRejectedValue(new Error('popup_window_error'))
    const { user } = renderAdminRoute(paths.admin.path)
    await overview()

    await user.click(screen.getByRole('button', { name: copy.signOut }))

    expect(await screen.findByRole('alert')).toHaveTextContent(
      copy.signOutFailed
    )
    expect(screen.getByRole('button', { name: copy.signOut })).toBeEnabled()
    expect(screen.getByTestId(AdminTestIds.OVERVIEW)).toBeInTheDocument()
  })

  // #8004
  it('given the Microsoft sign-out does not finish, when the organiser signs out, then the admin area asks for the sign-in and says Microsoft did not confirm the sign-out', async () => {
    signedIn()
    mockMsal.logoutPopup.mockImplementation(() => {
      mockMsal.getAllAccounts.mockReturnValue([])
      return Promise.reject(new Error('user_cancelled'))
    })
    const { user } = renderAdminRoute(paths.admin.path)
    await overview()

    await user.click(screen.getByRole('button', { name: copy.signOut }))

    expect(
      await screen.findByRole('heading', { name: SIGN_IN_HEADING })
    ).toBeInTheDocument()
    expect(screen.getByRole('alert')).toHaveTextContent(copy.signOutIncomplete)
    expect(screen.queryByTestId(AdminTestIds.OVERVIEW)).not.toBeInTheDocument()
  })
})

describe('AdminPage: tabs follow their feature flags', () => {
  beforeEach(() => {
    signedIn()
    seedOrderSummary(createOrderAdminSummary())
    seedCompetitionSummary(createCompetitionAdminSummary())
  })

  // #8005
  it.each([
    {
      flags: BOTH_ON,
      tabs: [
        copy.tabs.overview,
        copy.tabs.competitions,
        copy.tabs.shop,
        copy.tabs.accounts,
        copy.tabs.locations,
        copy.tabs.dashboard,
      ],
    },
    {
      flags: { ...ALL_OFF, Competitions: true },
      tabs: [
        copy.tabs.overview,
        copy.tabs.competitions,
        copy.tabs.accounts,
        copy.tabs.locations,
      ],
    },
    {
      flags: { ...ALL_OFF, Merch: true },
      tabs: [
        copy.tabs.overview,
        copy.tabs.shop,
        copy.tabs.accounts,
        copy.tabs.locations,
        copy.tabs.dashboard,
      ],
    },
  ])(
    'given $flags, when the admin area shows, then its tabs are $tabs',
    async ({ flags, tabs }) => {
      renderAdminRoute(paths.admin.path, flags)
      await overview()

      const nav = screen.getByRole('navigation', { name: copy.tabs.label })
      expect(
        within(nav)
          .getAllByRole('link')
          .map(link => link.textContent)
      ).toEqual(tabs)
    }
  )

  // #8005
  it.each([
    {
      flags: { ...ALL_OFF, Merch: true },
      route: paths.adminCompetitions.path,
      landing: paths.shop.path,
    },
    {
      flags: { ...ALL_OFF, Merch: true },
      route: paths.adminSignUpsAwaitingPayment.path,
      landing: paths.shop.path,
    },
    {
      flags: { ...ALL_OFF, Competitions: true },
      route: paths.adminShop.path,
      landing: paths.competitions.path,
    },
    {
      flags: { ...ALL_OFF, Competitions: true },
      route: paths.adminDashboard.path,
      landing: paths.competitions.path,
    },
  ])(
    'given $flags, when the organiser opens the absent tab $route, then they land on the default page',
    async ({ flags, route, landing }) => {
      // The default page is Competitions while competitions are on, else Shop (#9008).
      server.use(
        http.get(testApiUrl(API_ROUTES.products), () =>
          HttpResponse.json(createPaginatedProducts([], 1, 1))
        )
      )
      renderAdminRoute(route, flags)

      await waitFor(
        () =>
          expect(screen.getByTestId('router-probe-pathname')).toHaveTextContent(
            landing
          ),
        LAZY_PAGE
      )
      expect(screen.queryByTestId(AdminTestIds.ROOT)).not.toBeInTheDocument()
    }
  )
})

describe('AdminPage: only the organiser opens it', () => {
  // #8006
  it('given an account holder is signed in to their own account, when they open /admin, then they see only the organiser sign-in and no admin data is requested', async () => {
    mockAccountMsal.getAllAccounts.mockReturnValue([
      { username: 'aoife@example.test' },
    ])
    const shop = seedOrderSummary(createOrderAdminSummary())
    const competitions = seedCompetitionSummary(createCompetitionAdminSummary())

    renderAdminRoute(paths.admin.path)

    expect(
      await screen.findByRole('heading', { name: SIGN_IN_HEADING }, LAZY_PAGE)
    ).toBeInTheDocument()
    expect(screen.queryByTestId(AdminTestIds.OVERVIEW)).not.toBeInTheDocument()
    expect(screen.queryByTestId(AdminTestIds.TABS)).not.toBeInTheDocument()
    expect(shop.urls).toHaveLength(0)
    expect(competitions.urls).toHaveLength(0)
  })

  // #8006
  it.each([
    paths.adminCompetitions.path,
    paths.adminShop.path,
    paths.adminSignUpsAwaitingPayment.path,
  ])(
    'given a visitor, when they open %s, then they see only the organiser sign-in',
    async route => {
      seedSummaryError(COMPETITION_SUMMARY_API)

      renderAdminRoute(route)

      expect(
        await screen.findByRole('heading', { name: SIGN_IN_HEADING }, LAZY_PAGE)
      ).toBeInTheDocument()
      expect(screen.queryByTestId(AdminTestIds.TABS)).not.toBeInTheDocument()
    }
  )
})
