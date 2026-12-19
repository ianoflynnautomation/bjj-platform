import { STAFF_TOKEN } from '@/testing/factories/staff.factory'
import { signInAsStaff } from '@/testing/staff-session'
import { screen, waitFor, within } from '@testing-library/react'
import { afterEach, beforeEach, describe, it, expect, vi } from 'vitest'
import { uiContent } from '@/config/ui-content'
import { MerchAdminOrderTestIds } from '@/constants/merchDataTestIds'
import {
  renderAdminShopPage,
  seedAdminOrderPages,
  seedAdminOrders,
  seedAdminProducts,
  seedDispatch,
  seedOrdersCsv,
  seedRefund,
  seedShopSettings,
  seedUpdateShopSettings,
} from '@/features/merch-admin/testing/merch-admin-test-helpers'
import { createAdminOrder } from '@/testing/factories/order.factory'
import type { AdminOrderDto } from '@/types/orders'

const { orders: copy, settings, tabs } = uiContent.merchAdmin
const ORDERS = '/admin/shop?tab=orders'

function signedIn(): void {
  signInAsStaff()
}

function rowFor(number: string): HTMLElement {
  const row = screen
    .getAllByTestId(MerchAdminOrderTestIds.ROW)
    .find(candidate => within(candidate).queryByText(number))
  if (!row) {
    throw new Error(`No row for ${number}`)
  }
  return row
}

beforeEach(() => {
  seedAdminProducts([])
})

afterEach(() => {
  vi.restoreAllMocks()
  vi.clearAllMocks()
})

describe('AdminShopPage: orders', () => {
  // #6025: nothing about an order loads without the organiser's sign-in.
  it('given nobody is signed in, when the orders tab opens, then it asks for the organiser sign-in and requests no orders', async () => {
    const list = seedAdminOrders([createAdminOrder()])
    renderAdminShopPage(ORDERS)

    expect(
      await screen.findByRole('heading', {
        name: uiContent.staff.signIn.heading,
      })
    ).toBeInTheDocument()
    expect(list.requests).toHaveLength(0)
  })

  // #6018
  it('given orders, when the organiser opens the orders tab, then each shows its number, items and sizes, amount paid, shopper and delivery details and status, using the organiser token', async () => {
    signedIn()
    const order = createAdminOrder({
      number: 'BJE-20261123-AAAAAA',
      email: 'aoife@example.test',
    })
    const list = seedAdminOrders([order])
    renderAdminShopPage(ORDERS)

    expect(
      await screen.findByRole('tab', { name: tabs.orders, selected: true })
    ).toBeInTheDocument()
    const row = await screen.findByTestId(MerchAdminOrderTestIds.ROW)
    expect(
      within(row).getByTestId(MerchAdminOrderTestIds.ROW_NUMBER)
    ).toHaveTextContent('BJE-20261123-AAAAAA')
    expect(
      within(row).getByText(copy.item('Harp Rashguard', 'M', 2))
    ).toBeInTheDocument()
    expect(within(row).getByText('€96.50')).toBeInTheDocument()
    const shopper = within(row).getByTestId(MerchAdminOrderTestIds.ROW_SHOPPER)
    expect(shopper).toHaveTextContent('Aoife Byrne')
    expect(shopper).toHaveTextContent('aoife@example.test')
    expect(shopper).toHaveTextContent('1 Shop Street')
    expect(shopper).toHaveTextContent('H91 E2K3')
    expect(
      within(row).getByTestId(MerchAdminOrderTestIds.ROW_STATUS)
    ).toHaveTextContent(copy.statuses.CONFIRMED)
    expect(list.authorization[0]).toBe(`Bearer ${STAFF_TOKEN}`)
  })

  // #6018
  it('given orders in several statuses, when the organiser filters by a status, then the list is asked for that status only', async () => {
    signedIn()
    const list = seedAdminOrders([
      createAdminOrder({ number: 'BJE-1', status: 'CONFIRMED' }),
      createAdminOrder({ number: 'BJE-2', status: 'DISPATCHED' }),
    ])
    const { user } = renderAdminShopPage(ORDERS)

    await screen.findAllByTestId(MerchAdminOrderTestIds.ROW)
    await user.selectOptions(
      screen.getByLabelText(copy.filterLabel),
      'DISPATCHED'
    )

    await waitFor(() =>
      expect(screen.getAllByTestId(MerchAdminOrderTestIds.ROW)).toHaveLength(1)
    )
    expect(screen.getByText('BJE-2')).toBeInTheDocument()
    expect(list.requests.at(-1)?.get('status')).toBe('DISPATCHED')
  })

  // #6018
  it('given orders, when the organiser exports them, then the CSV is fetched with the organiser token and saved as a file', async () => {
    signedIn()
    seedAdminOrders([createAdminOrder()])
    const csv = seedOrdersCsv('number,createdAt\r\nBJE-1,2026-11-23\r\n')
    const createObjectURL = vi.fn(() => 'blob:orders')
    Object.assign(URL, { createObjectURL, revokeObjectURL: vi.fn() })
    const click = vi
      .spyOn(HTMLAnchorElement.prototype, 'click')
      .mockImplementation(() => {})
    const { user } = renderAdminShopPage(ORDERS)

    await user.click(await screen.findByRole('button', { name: copy.export }))

    await waitFor(() => expect(click).toHaveBeenCalled())
    expect(csv.calls).toHaveLength(1)
    expect(csv.authorization[0]).toBe(`Bearer ${STAFF_TOKEN}`)
    expect(createObjectURL).toHaveBeenCalled()
  })

  // #6019
  it('given a paid order, when the organiser marks it dispatched with a tracking reference, then that is sent and the row shows it dispatched', async () => {
    signedIn()
    const order = createAdminOrder({ number: 'BJE-SEND' })
    seedAdminOrders([order])
    const dispatched = seedDispatch(order.id, command => ({
      ...order,
      status: 'DISPATCHED',
      dispatch: {
        dispatchedAt: '2026-11-24T09:00:00Z',
        trackingReference: command.trackingReference ?? null,
      },
    }))
    const { user } = renderAdminShopPage(ORDERS)

    await screen.findByText('BJE-SEND')
    await user.type(
      screen.getByLabelText(copy.trackingLabel('BJE-SEND')),
      'AN123456789IE'
    )
    await user.click(
      within(rowFor('BJE-SEND')).getByRole('button', { name: copy.dispatch })
    )

    expect(
      await screen.findByText(copy.dispatched('BJE-SEND'))
    ).toBeInTheDocument()
    expect(dispatched.calls).toEqual([{ trackingReference: 'AN123456789IE' }])
    expect(dispatched.authorization[0]).toBe(`Bearer ${STAFF_TOKEN}`)
    expect(
      within(rowFor('BJE-SEND')).getByTestId(MerchAdminOrderTestIds.ROW_STATUS)
    ).toHaveTextContent(copy.statuses.DISPATCHED)
    expect(
      within(rowFor('BJE-SEND')).getByText(copy.tracking('AN123456789IE'))
    ).toBeInTheDocument()
  })

  // #9251 (spec 010 slice S9): merch sold at the till is listed with the shop's orders, handed over, and refunded through billing.
  it('given merch sold at the front desk, when the owner opens the orders tab, then it is marked as sold at the desk with no address and no shop refund', async () => {
    signedIn()
    seedAdminOrders([
      createAdminOrder({
        number: 'BJE-DESK',
        status: 'DISPATCHED',
        channel: 'POS',
        email: null,
        address: null,
      }),
    ])
    renderAdminShopPage(ORDERS)

    await screen.findByText('BJE-DESK')
    const row = rowFor('BJE-DESK')
    expect(
      within(row).getByTestId(MerchAdminOrderTestIds.ROW_SHOPPER)
    ).toHaveTextContent(copy.soldAtDesk)
    expect(
      within(row).queryByRole('button', { name: copy.refund })
    ).not.toBeInTheDocument()
  })

  // #6020
  it('given a paid order, when the organiser confirms the warning, then it is refunded in full without the dispatched confirmation', async () => {
    signedIn()
    const order = createAdminOrder({ number: 'BJE-BACK' })
    seedAdminOrders([order])
    const refunded = seedRefund(order.id, () => refundedCopy(order, 'REFUNDED'))
    const confirm = vi.spyOn(window, 'confirm').mockReturnValue(true)
    const { user } = renderAdminShopPage(ORDERS)

    await screen.findByText('BJE-BACK')
    await user.click(
      within(rowFor('BJE-BACK')).getByRole('button', { name: copy.refund })
    )

    expect(
      await screen.findByText(copy.refunded('BJE-BACK'))
    ).toBeInTheDocument()
    expect(confirm).toHaveBeenCalledWith(
      copy.refundConfirm('BJE-BACK', '€96.50')
    )
    expect(refunded.calls).toEqual([{ confirmDispatched: false }])
    expect(
      within(rowFor('BJE-BACK')).getByTestId(MerchAdminOrderTestIds.ROW_REFUND)
    ).toHaveTextContent(copy.refundStatuses.REFUNDED)
  })

  // #6020: the system allows a refund of a dispatched order only after a warning that the goods have left.
  it('given a dispatched order, when the organiser refunds it, then the warning says the goods have left and the refund confirms that', async () => {
    signedIn()
    const order = createAdminOrder({ number: 'BJE-GONE', status: 'DISPATCHED' })
    seedAdminOrders([order])
    const refunded = seedRefund(order.id, () => refundedCopy(order, 'REFUNDED'))
    const confirm = vi.spyOn(window, 'confirm').mockReturnValue(true)
    const { user } = renderAdminShopPage(ORDERS)

    await screen.findByText('BJE-GONE')
    await user.click(
      within(rowFor('BJE-GONE')).getByRole('button', { name: copy.refund })
    )

    await waitFor(() => expect(refunded.calls).toHaveLength(1))
    expect(confirm).toHaveBeenCalledWith(
      copy.refundDispatchedConfirm('BJE-GONE', '€96.50')
    )
    expect(refunded.calls[0]).toEqual({ confirmDispatched: true })
  })

  // #6020
  it('given the organiser cancels the warning, then nothing is refunded', async () => {
    signedIn()
    const order = createAdminOrder({ number: 'BJE-KEEP' })
    seedAdminOrders([order])
    const refunded = seedRefund(order.id, () => refundedCopy(order, 'REFUNDED'))
    vi.spyOn(window, 'confirm').mockReturnValue(false)
    const { user } = renderAdminShopPage(ORDERS)

    await screen.findByText('BJE-KEEP')
    await user.click(
      within(rowFor('BJE-KEEP')).getByRole('button', { name: copy.refund })
    )

    expect(refunded.calls).toHaveLength(0)
  })

  // #6021
  it('given a refund Stripe could not complete, when the organiser looks at the order, then it shows refund pending and offers a retry', async () => {
    signedIn()
    const order = refundedCopy(
      createAdminOrder({ number: 'BJE-STUCK' }),
      'FAILED'
    )
    seedAdminOrders([order])
    const retried = seedRefund(order.id, () => refundedCopy(order, 'REFUNDED'))
    vi.spyOn(window, 'confirm').mockReturnValue(true)
    const { user } = renderAdminShopPage(ORDERS)

    const row = await screen.findByTestId(MerchAdminOrderTestIds.ROW)
    expect(
      within(row).getByTestId(MerchAdminOrderTestIds.ROW_REFUND)
    ).toHaveTextContent(copy.refundStatuses.FAILED)
    expect(
      within(row).queryByRole('button', { name: copy.dispatch })
    ).not.toBeInTheDocument()
    await user.click(
      within(row).getByRole('button', { name: copy.retryRefund })
    )

    await waitFor(() => expect(retried.calls).toHaveLength(1))
    expect(
      await within(rowFor('BJE-STUCK')).findByText(copy.refundStatuses.REFUNDED)
    ).toBeInTheDocument()
  })

  // #6018
  it('given an order paid at Stripe with no confirmation, then the row says to check Stripe', async () => {
    signedIn()
    seedAdminOrders([
      createAdminOrder({
        number: 'BJE-LOST',
        status: 'AWAITING_PAYMENT',
        paymentUnconfirmed: true,
      }),
    ])
    renderAdminShopPage(ORDERS)

    expect(await screen.findByText(copy.paymentUnconfirmed)).toBeInTheDocument()
  })

  // #7023, #7025: a released order belongs to no account; the organiser still fulfils it.
  it('given an order released by an account deletion, then the list marks it released and only that one', async () => {
    signedIn()
    seedAdminOrders([
      createAdminOrder({
        number: 'BJE-RELEASED',
        releasedAt: '2026-05-31T00:00:00Z',
      }),
      createAdminOrder({ number: 'BJE-LINKED' }),
    ])
    renderAdminShopPage(ORDERS)

    expect(await screen.findAllByText(copy.released)).toHaveLength(1)
    const releasedRow = screen.getByText('BJE-RELEASED').closest('tr')
    expect(releasedRow).toHaveTextContent(copy.released)
  })

  // #6018
  it('given no orders, then the tab says so', async () => {
    signedIn()
    seedAdminOrders([])
    renderAdminShopPage(ORDERS)

    expect(
      await screen.findByTestId(MerchAdminOrderTestIds.EMPTY)
    ).toHaveTextContent(copy.empty)
  })
})

describe('AdminShopPage: orders, more than one page', () => {
  // #6018: the list shows every order, so it pages.
  it('given more orders than fit on a page, when the organiser goes to the next page, then the next page of orders is shown', async () => {
    signedIn()
    const pages = seedAdminOrderPages([
      [createAdminOrder({ number: 'BJE-PAGE-ONE' })],
      [createAdminOrder({ number: 'BJE-PAGE-TWO' })],
    ])
    const { user } = renderAdminShopPage(ORDERS)

    expect(await screen.findByText('BJE-PAGE-ONE')).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: /next page/i }))

    expect(await screen.findByText('BJE-PAGE-TWO')).toBeInTheDocument()
    expect(screen.queryByText('BJE-PAGE-ONE')).not.toBeInTheDocument()
    expect(pages.pagesAsked).toContain(2)
  })
})

describe('AdminShopPage: late payments and the export name', () => {
  // #6021: a late payment Stripe would not refund is paid, not "Not paid", and its refund can be retried.
  it('given a late payment whose automatic refund failed, then the row says it was paid late and offers a retry that refunds it', async () => {
    signedIn()
    const late = {
      ...createAdminOrder({ number: 'BJE-LATE', paymentStatus: 'PAID' }),
      status: 'EXPIRED' as const,
      refund: {
        status: 'FAILED' as const,
        amountCents: 9650,
        attempts: 1,
        requestedAt: '2026-11-24T09:00:00Z',
        completedAt: null,
        failureReason: 'Stripe refused the refund',
      },
    }
    seedAdminOrders([late])
    const retried = seedRefund(late.id, () => refundedCopy(late, 'REFUNDED'))
    const { user } = renderAdminShopPage(ORDERS)

    const row = await screen.findByTestId(MerchAdminOrderTestIds.ROW)
    expect(
      within(row).getByTestId(MerchAdminOrderTestIds.ROW_STATUS)
    ).toHaveTextContent(copy.paidLate)
    expect(
      within(row).queryByRole('button', { name: copy.refund })
    ).not.toBeInTheDocument()
    await user.click(
      within(row).getByRole('button', { name: copy.retryRefund })
    )

    await waitFor(() => expect(retried.calls).toHaveLength(1))
  })

  // #6018: the export is named by today's Irish date, as the API names it.
  it('given it is just after midnight in Ireland but still yesterday in UTC, when the organiser exports, then the file is named by the Irish date', async () => {
    vi.useFakeTimers({ toFake: ['Date'] })
    vi.setSystemTime(new Date('2026-06-30T23:30:00Z'))
    signedIn()
    seedAdminOrders([createAdminOrder()])
    seedOrdersCsv('number\r\n')
    Object.assign(URL, {
      createObjectURL: vi.fn(() => 'blob:orders'),
      revokeObjectURL: vi.fn(),
    })
    const names: string[] = []
    vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(function (
      this: HTMLAnchorElement
    ) {
      names.push(this.download)
    })
    const { user } = renderAdminShopPage(ORDERS)

    await user.click(await screen.findByRole('button', { name: copy.export }))

    await waitFor(() => expect(names).toEqual(['order-2026-07-01.csv']))
    vi.useRealTimers()
  })
})

describe('AdminShopPage: settings', () => {
  it('given the settings tab, when the organiser sets the delivery fee, then it is saved in cents with the version it was read at', async () => {
    signedIn()
    seedShopSettings({ deliveryFeeCents: 650, version: 3 })
    const saved = seedUpdateShopSettings(command => ({
      deliveryFeeCents: command.deliveryFeeCents,
      version: 4,
    }))
    const { user } = renderAdminShopPage('/admin/shop?tab=settings')

    const fee = await screen.findByLabelText(settings.fee)
    await waitFor(() => expect(fee).toHaveValue('6.50'))
    await user.clear(fee)
    await user.type(fee, '7.95')
    await user.click(screen.getByRole('button', { name: settings.save }))

    expect(await screen.findByText(settings.saved)).toBeInTheDocument()
    expect(saved.calls).toEqual([{ deliveryFeeCents: 795, version: 3 }])
    expect(saved.authorization[0]).toBe(`Bearer ${STAFF_TOKEN}`)
  })

  it('given a fee over €50, then it is refused before anything is sent', async () => {
    signedIn()
    seedShopSettings({ deliveryFeeCents: 0, version: 0 })
    const saved = seedUpdateShopSettings(() => null)
    const { user } = renderAdminShopPage('/admin/shop?tab=settings')

    const fee = await screen.findByLabelText(settings.fee)
    await user.clear(fee)
    await user.type(fee, '50.01')
    await user.click(screen.getByRole('button', { name: settings.save }))

    expect(await screen.findByText(settings.feeInvalid)).toBeInTheDocument()
    expect(saved.calls).toHaveLength(0)
  })

  it('given someone else saved the settings meanwhile, then the organiser is told to reload', async () => {
    signedIn()
    seedShopSettings({ deliveryFeeCents: 0, version: 0 })
    seedUpdateShopSettings(() => null)
    const { user } = renderAdminShopPage('/admin/shop?tab=settings')

    const fee = await screen.findByLabelText(settings.fee)
    await user.clear(fee)
    await user.type(fee, '5')
    await user.click(screen.getByRole('button', { name: settings.save }))

    expect(
      await screen.findByText(uiContent.merchAdmin.errors.staleSettings)
    ).toBeInTheDocument()
  })
})

function refundedCopy(
  order: AdminOrderDto,
  refundStatus: 'PENDING' | 'REFUNDED' | 'FAILED'
): AdminOrderDto {
  return {
    ...order,
    status: 'REFUNDED',
    refund: {
      status: refundStatus,
      amountCents: order.totalCents,
      attempts: 1,
      requestedAt: '2026-11-24T09:00:00Z',
      completedAt: refundStatus === 'REFUNDED' ? '2026-11-24T09:00:01Z' : null,
      failureReason:
        refundStatus === 'FAILED' ? 'Stripe refused the refund' : null,
    },
  }
}
