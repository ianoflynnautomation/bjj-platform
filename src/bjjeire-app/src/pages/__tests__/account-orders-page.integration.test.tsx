import { screen, waitFor, within } from '@testing-library/react'
import type { JSX } from 'react'
import { Link, Route, Routes } from 'react-router'
import AccountOrderPage from '@/pages/AccountOrderPage'
import { useCheckoutAccount } from '@/features/merch/hooks/useCheckoutAccount'
import { renderWithProviders } from '@/testing/render-utils'
import { http, HttpResponse } from 'msw'
import { server } from '@/testing/msw/server'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import {
  AccountOrdersTestIds,
  AccountTabsTestIds,
} from '@/constants/accountDataTestIds'
import { OrderPageTestIds } from '@/constants/merchDataTestIds'
import {
  captureResumeOwnCheckout,
  renderShopRoute,
  ACCOUNT_ORDERS_API,
  seedOwnOrder,
  seedOwnOrders,
} from '@/features/merch/testing/order-test-helpers'
import {
  createOrder,
  createOrderCheckout,
  createOrderSummary,
} from '@/testing/factories/order.factory'
import { formatPrice } from '@/features/merch/utils/merch-format'
import { seedOwnProfile } from '@/features/account/testing/account-test-helpers'
import { createBasicAccount } from '@/testing/factories/account.factory'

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

const { orders: copy } = uiContent.account
const { order: orderCopy } = uiContent.merch
const assign = vi.fn<(url: string) => void>()

const NEWER = '0000000000000000000a0101'
const OLDER = '0000000000000000000a0102'

beforeEach(() => {
  accountMsal.getAllAccounts.mockReturnValue([{ username: 'aoife' }])
  vi.stubGlobal('location', { href: window.location.href, assign })
})

afterEach(() => {
  vi.unstubAllGlobals()
  assign.mockReset()
})

// ds-allow-hardcode:start: an issue number, not a colour
describe('Account orders (#7008, #7009, #7010)', () => {
  // ds-allow-hardcode:end
  // #7008
  it('given an account with orders, when the holder opens Orders, then each order shows its number, date, items, total and status in the order the API gives, and an unpaid one can be paid', async () => {
    const list = seedOwnOrders([
      createOrderSummary({
        id: NEWER,
        number: 'BJE-20261123-NEWER1',
        status: 'AWAITING_PAYMENT',
        canResumePayment: true,
        totalCents: 4500,
        itemCount: 1,
      }),
      createOrderSummary({
        id: OLDER,
        number: 'BJE-20261120-OLDER1',
        status: 'CONFIRMED',
        totalCents: 9650,
        itemCount: 2,
      }),
    ])
    const resume = captureResumeOwnCheckout(NEWER, () => ({
      status: 200,
      body: { ...createOrderCheckout({ orderId: NEWER }) },
    }))
    const { user } = renderShopRoute(paths.accountOrders.getHref())

    const rows = await screen.findAllByTestId(AccountOrdersTestIds.ROW)
    expect(rows).toHaveLength(2)
    expect(rows[0]).toHaveTextContent('BJE-20261123-NEWER1')
    expect(rows[0]).toHaveTextContent(orderCopy.statuses.AWAITING_PAYMENT)
    expect(rows[0]).toHaveTextContent('€45.00')
    expect(rows[0]).toHaveTextContent(copy.itemCount(1))
    expect(rows[1]).toHaveTextContent('BJE-20261120-OLDER1')
    expect(rows[1]).toHaveTextContent(orderCopy.statuses.CONFIRMED)
    expect(rows[1]).toHaveTextContent(copy.itemCount(2))
    expect(
      within(rows[1]).queryByTestId(AccountOrdersTestIds.ROW_RESUME)
    ).not.toBeInTheDocument()
    expect(
      within(rows[0]).getByRole('link', {
        name: copy.view('BJE-20261123-NEWER1'),
      })
    ).toHaveAttribute('href', paths.accountOrder.getHref(NEWER))
    expect(list.authorizations()).toEqual(['Bearer account-token'])

    await user.click(
      within(rows[0]).getByTestId(AccountOrdersTestIds.ROW_RESUME)
    )

    await waitFor(() => expect(resume.calls()).toBe(1))
    await waitFor(() =>
      expect(assign).toHaveBeenCalledWith(
        'https://checkout.stripe.com/c/pay/cs_test_shop_1'
      )
    )
  })

  // #7008
  it('given an account with no orders, when the holder opens Orders, then it says so', async () => {
    seedOwnOrders([])
    renderShopRoute(paths.accountOrders.getHref())

    expect(
      await screen.findByTestId(AccountOrdersTestIds.EMPTY)
    ).toHaveTextContent(copy.empty)
  })

  // #7008: every linked order, not the first page only.
  it('given more orders than one page holds, when the holder opens Orders, then every order is listed', async () => {
    seedOwnOrders(
      Array.from({ length: 101 }, (_, index) =>
        createOrderSummary({
          id: `0000000000000000000b${index.toString(16).padStart(4, '0')}`,
          number: `BJE-20261123-N${index.toString().padStart(5, '0')}`,
        })
      )
    )
    renderShopRoute(paths.accountOrders.getHref())

    expect(await screen.findAllByTestId(AccountOrdersTestIds.ROW)).toHaveLength(
      101
    )
    expect(
      screen.getByText(orderCopy.title('BJE-20261123-N00100'))
    ).toBeInTheDocument()
  })

  // #7009
  it('given a linked order, when the holder opens it, then they see its items, amounts, delivery details, status and tracking', async () => {
    const order = createOrder({
      id: OLDER,
      number: 'BJE-20261120-OLDER1',
      status: 'DISPATCHED',
      dispatch: {
        dispatchedAt: '2026-11-21T10:00:00Z',
        trackingReference: 'AN123456789IE',
      },
    })
    seedOwnOrder(OLDER, order)
    renderShopRoute(paths.accountOrder.getHref(OLDER))

    expect(
      await screen.findByTestId(OrderPageTestIds.NUMBER)
    ).toHaveTextContent('BJE-20261120-OLDER1')
    expect(screen.getByTestId(OrderPageTestIds.STATUS)).toHaveTextContent(
      orderCopy.statuses.DISPATCHED
    )
    expect(screen.getByTestId(OrderPageTestIds.MESSAGE)).toHaveTextContent(
      'AN123456789IE'
    )
    expect(screen.getAllByTestId(OrderPageTestIds.LINE).length).toBeGreaterThan(
      0
    )
    expect(screen.getByTestId(OrderPageTestIds.TOTAL)).toHaveTextContent(
      formatPrice(order.totalCents)
    )
    expect(screen.getByTestId(OrderPageTestIds.ADDRESS)).toHaveTextContent(
      order.address.name
    )
    expect(
      screen.queryByTestId(OrderPageTestIds.RESUME)
    ).not.toBeInTheDocument()
  })

  // #7002 (QA 2026-11-29): an order's page sits under Orders, so that tab stays the current one.
  it('given a linked order, when the holder opens it, then the Orders tab is marked as the current page', async () => {
    seedOwnOrder(OLDER, createOrder({ id: OLDER }))
    renderShopRoute(paths.accountOrder.getHref(OLDER))

    await screen.findByTestId(OrderPageTestIds.NUMBER)
    expect(screen.getByTestId(AccountTabsTestIds.ORDERS)).toHaveAttribute(
      'aria-current',
      'page'
    )
    expect(screen.getByTestId(AccountTabsTestIds.DETAILS)).not.toHaveAttribute(
      'aria-current'
    )
  })

  // #7009: the refund, once one was asked for.
  it('given a refunded order, when the holder opens it, then it says the refund is on its way', async () => {
    seedOwnOrder(
      OLDER,
      createOrder({ id: OLDER, status: 'REFUNDED', refundStatus: 'PENDING' })
    )
    renderShopRoute(paths.accountOrder.getHref(OLDER))

    expect(
      await screen.findByTestId(OrderPageTestIds.STATUS)
    ).toHaveTextContent(orderCopy.statuses.REFUNDED)
    expect(screen.getByTestId(OrderPageTestIds.MESSAGE)).toHaveTextContent(
      orderCopy.refundPending
    )
  })

  // #7010
  it('given an order that is not linked to the account, when the holder opens it, then they are told it is not in this account', async () => {
    seedOwnOrder(NEWER, null)
    renderShopRoute(paths.accountOrder.getHref(NEWER))

    expect(
      await screen.findByTestId(OrderPageTestIds.NOT_FOUND)
    ).toHaveTextContent(orderCopy.notFound.message)
    expect(
      screen.getByRole('link', { name: orderCopy.backToOrders })
    ).toHaveAttribute('href', paths.accountOrders.getHref())
  })
})

// ds-allow-hardcode:start: an issue number, not a colour
describe('Account orders and the verified email (#7013)', () => {
  // ds-allow-hardcode:end
  // #7013
  it('given an account whose email the sign-in did not verify, when the holder opens Orders, then they are told guest orders are not shown and how to see them', async () => {
    seedOwnProfile(createBasicAccount({ email: null, emailVerified: false }))
    seedOwnOrders([createOrderSummary({ id: NEWER })])
    renderShopRoute(paths.accountOrders.getHref())

    expect(
      await screen.findByTestId(AccountOrdersTestIds.UNVERIFIED_EMAIL)
    ).toHaveTextContent(copy.unverifiedEmail)
    expect(await screen.findAllByTestId(AccountOrdersTestIds.ROW)).toHaveLength(
      1
    )
  })

  // #7013: a verified email needs no notice.
  it('given an account whose email the sign-in verified, when the holder opens Orders, then no notice shows', async () => {
    seedOwnProfile(createBasicAccount())
    seedOwnOrders([createOrderSummary({ id: NEWER })])
    renderShopRoute(paths.accountOrders.getHref())

    expect(await screen.findAllByTestId(AccountOrdersTestIds.ROW)).toHaveLength(
      1
    )
    expect(
      screen.queryByTestId(AccountOrdersTestIds.UNVERIFIED_EMAIL)
    ).not.toBeInTheDocument()
  })
})

// ds-allow-hardcode:start: an issue number, not a colour
describe('Order mail links (#7018)', () => {
  // ds-allow-hardcode:end
  // #7018: the mail's "View your order" link, opened signed out.
  it('given a signed-out shopper, when they open an order link, then sign-in comes first and the order shows after it on the same address', async () => {
    accountMsal.getAllAccounts.mockReturnValue([])
    accountMsal.loginPopup.mockImplementationOnce(() => {
      accountMsal.getAllAccounts.mockReturnValue([{ username: 'aoife' }])
      return Promise.resolve({})
    })
    let reads = 0
    server.use(
      http.get(`${ACCOUNT_ORDERS_API}/${NEWER}`, () => {
        reads += 1
        return HttpResponse.json({
          ...createOrder({ id: NEWER, number: 'BJE-20261123-MAILED' }),
        })
      })
    )
    const { user } = renderShopRoute(paths.accountOrder.getHref(NEWER))

    await user.click(
      await screen.findByRole('button', {
        name: uiContent.account.signIn.button,
      })
    )

    expect(
      await screen.findByRole('heading', {
        name: orderCopy.title('BJE-20261123-MAILED'),
      })
    ).toBeInTheDocument()
    expect(reads).toBe(1)
  })

  // #7018: signed in with another email than the order's.
  it('given an order that is not in the account, when the holder opens its link, then they see which email they are signed in with and can sign in with another one', async () => {
    accountMsal.logoutPopup.mockImplementationOnce(() => {
      accountMsal.getAllAccounts.mockReturnValue([])
      return Promise.resolve()
    })
    seedOwnProfile(createBasicAccount({ email: 'other@example.test' }))
    seedOwnOrder(NEWER, null)
    const { user } = renderShopRoute(paths.accountOrder.getHref(NEWER))

    const notFound = await screen.findByTestId(OrderPageTestIds.NOT_FOUND)
    expect(notFound).toHaveTextContent(orderCopy.notFound.message)
    expect(
      await within(notFound).findByText(
        orderCopy.notFound.signedInAs('other@example.test')
      )
    ).toBeInTheDocument()

    await user.click(
      within(notFound).getByRole('button', {
        name: orderCopy.notFound.otherEmail,
      })
    )

    expect(accountMsal.logoutPopup).toHaveBeenCalled()
    expect(
      await screen.findByRole('button', {
        name: uiContent.account.signIn.button,
      })
    ).toBeInTheDocument()
  })

  // #7018, FR-013: switching to another email leaves nothing of the first account on screen.
  it("given a holder who switches to another email from an order link, when the new account opens its orders, then none of the first account's orders show, even for a moment", async () => {
    accountMsal.logoutPopup.mockImplementationOnce(() => {
      accountMsal.getAllAccounts.mockReturnValue([])
      return Promise.resolve()
    })
    accountMsal.loginPopup.mockImplementationOnce(() => {
      accountMsal.getAllAccounts.mockReturnValue([{ username: 'second' }])
      return Promise.resolve({})
    })
    seedOwnOrders([
      createOrderSummary({ id: NEWER, number: 'BJE-20261123-FIRST1' }),
    ])
    seedOwnOrder(NEWER, null)
    const { user } = renderShopRoute(paths.accountOrders.getHref(), {
      productionCache: true,
    })
    await user.click(
      await screen.findByRole('link', {
        name: copy.view('BJE-20261123-FIRST1'),
      })
    )
    const notFound = await screen.findByTestId(OrderPageTestIds.NOT_FOUND)

    seedOwnOrders([])
    await user.click(
      within(notFound).getByRole('button', {
        name: orderCopy.notFound.otherEmail,
      })
    )
    await user.click(
      await screen.findByRole('button', {
        name: uiContent.account.signIn.button,
      })
    )
    await user.click(
      await screen.findByRole('link', { name: orderCopy.backToOrders })
    )

    expect(screen.queryAllByTestId(AccountOrdersTestIds.ROW)).toHaveLength(0)
    expect(screen.queryByText(/BJE-20261123-FIRST1/u)).toBeNull()
    expect(
      await screen.findByTestId(AccountOrdersTestIds.EMPTY)
    ).toBeInTheDocument()
  })

  // #7018, #7006: checkout's signed-in details belong to the account signed in now.
  it("given a holder who switches to another email from an order link, when checkout reads who is signed in, then it never shows the first account's email", async () => {
    accountMsal.logoutPopup.mockImplementationOnce(() => {
      accountMsal.getAllAccounts.mockReturnValue([])
      return Promise.resolve()
    })
    accountMsal.loginPopup.mockImplementationOnce(() => {
      accountMsal.getAllAccounts.mockReturnValue([{ username: 'second' }])
      return Promise.resolve({})
    })
    seedOwnProfile(createBasicAccount({ email: 'first@example.test' }))
    seedOwnOrder(NEWER, null)
    // What CheckoutPage reads, on a page of its own, with a way to the order link.
    const CheckoutReader = function CheckoutReader(): JSX.Element {
      const { account, isLoading } = useCheckoutAccount()
      return (
        <div>
          <p>{isLoading ? 'checking' : (account?.email ?? 'guest')}</p>
          <Link to={paths.accountOrder.getHref(NEWER)}>order link</Link>
        </div>
      )
    }
    const { user } = renderWithProviders(
      <Routes>
        <Route path={paths.accountOrders.path} element={<CheckoutReader />} />
        <Route path={paths.accountOrder.path} element={<AccountOrderPage />} />
      </Routes>,
      {
        initialRoutes: [paths.accountOrders.getHref()],
        featureFlags: { Merch: true },
        productionCache: true,
      }
    )
    expect(await screen.findByText('first@example.test')).toBeInTheDocument()

    await user.click(screen.getByRole('link', { name: 'order link' }))
    const notFound = await screen.findByTestId(OrderPageTestIds.NOT_FOUND)
    seedOwnProfile(createBasicAccount({ email: 'second@example.test' }))
    await user.click(
      within(notFound).getByRole('button', {
        name: orderCopy.notFound.otherEmail,
      })
    )
    await user.click(
      await screen.findByRole('button', {
        name: uiContent.account.signIn.button,
      })
    )
    await user.click(
      await screen.findByRole('link', { name: orderCopy.backToOrders })
    )

    expect(screen.queryByText('first@example.test')).toBeNull()
    expect(await screen.findByText('second@example.test')).toBeInTheDocument()
  })
})
