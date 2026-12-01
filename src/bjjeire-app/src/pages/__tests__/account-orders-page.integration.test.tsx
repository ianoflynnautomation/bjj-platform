import { screen, waitFor, within } from '@testing-library/react'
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

describe('Account orders (#7008, #7009, #7010)', () => {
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

describe('Account orders and the verified email (#7013)', () => {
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
