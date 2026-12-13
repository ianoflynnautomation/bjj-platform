import { STAFF_TOKEN } from '@/testing/factories/staff.factory'
import { signInAsStaff } from '@/testing/staff-session'
import { screen, waitFor, within } from '@testing-library/react'
import { afterEach, beforeEach, describe, it, expect, vi } from 'vitest'
import { uiContent } from '@/config/ui-content'
import { MerchAdminDashboardTestIds } from '@/constants/merchDataTestIds'
import { formatPrice } from '@/features/merch/utils/merch-format'
import {
  renderAdminDashboardPage,
  seedAdminProducts,
  seedDashboard,
  seedDashboardError,
} from '@/features/merch-admin/testing/merch-admin-test-helpers'
import {
  createDashboard,
  createDashboardProduct,
  createDashboardStock,
} from '@/testing/factories/order.factory'

const { dashboard: copy } = uiContent.merchAdmin
const { tabs } = uiContent.admin

function signedIn(): void {
  signInAsStaff()
}

/** The figure shown under one totals tile's label. */
function total(label: string): string {
  const tile = screen
    .getAllByTestId(MerchAdminDashboardTestIds.TOTAL)
    .find(candidate => within(candidate).queryByText(label))
  if (!tile) {
    throw new Error(`No tile for ${label}`)
  }
  return within(tile).getByTestId(MerchAdminDashboardTestIds.TOTAL_VALUE)
    .textContent
}

beforeEach(() => {
  seedAdminProducts([])
})

afterEach(() => {
  vi.restoreAllMocks()
  vi.clearAllMocks()
})

describe('AdminShopPage: dashboard', () => {
  // #6025: no figures load without the organiser's sign-in.
  it('given nobody is signed in, when the dashboard tab opens, then it asks for the organiser sign-in and requests no figures', async () => {
    const dashboard = seedDashboard(() => createDashboard())
    renderAdminDashboardPage()

    expect(
      await screen.findByRole('heading', {
        name: uiContent.staff.signIn.heading,
      })
    ).toBeInTheDocument()
    expect(dashboard.calls).toHaveLength(0)
  })

  // #6022
  it("given orders today, when the organiser opens the dashboard, then it shows today's paid orders, money taken, refunded and net, using the organiser token", async () => {
    signedIn()
    const dashboard = seedDashboard(() =>
      createDashboard({
        orders: 3,
        takenCents: 16500,
        refundedCents: 4500,
        netCents: 12000,
      })
    )
    renderAdminDashboardPage()

    expect(
      await screen.findByRole('heading', { level: 1, name: copy.heading })
    ).toBeInTheDocument()
    await waitFor(() => expect(total(copy.orders)).toBe('3'))
    expect(total(copy.taken)).toBe(formatPrice(16500, 'EUR'))
    expect(total(copy.refunded)).toBe(formatPrice(4500, 'EUR'))
    expect(total(copy.net)).toBe(formatPrice(12000, 'EUR'))
    expect(dashboard.calls[0].get('period')).toBe('TODAY')
    expect(dashboard.authorization[0]).toBe(`Bearer ${STAFF_TOKEN}`)
  })

  // #6022
  it('given the dashboard, when the organiser picks another period, then it asks for that period and shows its figures', async () => {
    signedIn()
    const dashboard = seedDashboard(params =>
      params.get('period') === 'LAST_7_DAYS'
        ? createDashboard({
            period: 'LAST_7_DAYS',
            from: '2026-11-17',
            orders: 9,
          })
        : createDashboard({ orders: 3 })
    )
    const { user } = renderAdminDashboardPage()
    await waitFor(() => expect(total(copy.orders)).toBe('3'))

    await user.selectOptions(
      screen.getByLabelText(copy.periodLabel),
      copy.periods.LAST_7_DAYS
    )

    await waitFor(() => expect(total(copy.orders)).toBe('9'))
    expect(dashboard.calls.at(-1)?.get('period')).toBe('LAST_7_DAYS')
    expect(
      screen.getByTestId(MerchAdminDashboardTestIds.RANGE)
    ).toHaveTextContent(copy.range('2026-11-17', '2026-11-23'))
  })

  // #6022
  it('given two dates, when the organiser enters them, then it asks only once both are valid, and says when from is after to', async () => {
    signedIn()
    const dashboard = seedDashboard(params =>
      createDashboard({
        period: 'CUSTOM',
        from: params.get('from') ?? '',
        to: params.get('to') ?? '',
        orders: 12,
      })
    )
    const { user } = renderAdminDashboardPage()
    await waitFor(() => expect(dashboard.calls).toHaveLength(1))

    await user.selectOptions(
      screen.getByLabelText(copy.periodLabel),
      copy.periods.CUSTOM
    )
    await user.type(screen.getByLabelText(copy.from), '2026-11-20')
    await user.type(screen.getByLabelText(copy.to), '2026-11-01')

    expect(await screen.findByText(copy.datesInvalid)).toBeInTheDocument()
    expect(dashboard.calls).toHaveLength(1)

    await user.clear(screen.getByLabelText(copy.to))
    await user.type(screen.getByLabelText(copy.to), '2026-11-23')

    await waitFor(() => expect(total(copy.orders)).toBe('12'))
    const asked = dashboard.calls.at(-1)
    expect(asked?.get('period')).toBe('CUSTOM')
    expect(asked?.get('from')).toBe('2026-11-20')
    expect(asked?.get('to')).toBe('2026-11-23')
    expect(screen.queryByText(copy.datesInvalid)).not.toBeInTheDocument()
  })

  // #6023
  it('given sales of several products, when the organiser views the dashboard, then best sellers are listed in the order given with units, money and sizes', async () => {
    signedIn()
    seedDashboard(() =>
      createDashboard({
        byProduct: [
          createDashboardProduct({
            name: 'Harp Rashguard',
            units: 4,
            cents: 17500,
            bySize: [
              { sizeId: 'M', units: 3, cents: 13000 },
              { sizeId: 'L', units: 1, cents: 4500 },
            ],
          }),
          createDashboardProduct({
            name: 'Harp Shorts',
            kind: 'SHORTS',
            units: 1,
            cents: 3000,
            bySize: [{ sizeId: 'S', units: 1, cents: 3000 }],
          }),
        ],
      })
    )
    renderAdminDashboardPage()

    const table = await screen.findByRole('table', {
      name: copy.bestSellersLabel,
    })
    const rows = within(table).getAllByTestId(
      MerchAdminDashboardTestIds.BEST_SELLER_ROW
    )
    expect(rows).toHaveLength(2)
    expect(rows[0]).toHaveTextContent('Harp Rashguard')
    // Units and money per size, not only per product (#6023).
    expect(rows[0]).toHaveTextContent(
      copy.size('M', 3, formatPrice(13000, 'EUR'))
    )
    expect(rows[0]).toHaveTextContent(
      copy.size('L', 1, formatPrice(4500, 'EUR'))
    )
    expect(rows[0]).toHaveTextContent(formatPrice(17500, 'EUR'))
    expect(
      within(rows[0]).getByTestId(MerchAdminDashboardTestIds.UNITS)
    ).toHaveTextContent('4')
    expect(rows[1]).toHaveTextContent('Harp Shorts')
  })

  // #9113
  it('given sales in euros and dollars, when the organiser views the dashboard, then each currency is totalled on its own', async () => {
    signedIn()
    seedDashboard(() =>
      createDashboard({
        currency: 'EUR',
        orders: 2,
        takenCents: 9000,
        refundedCents: 0,
        netCents: 9000,
        byProduct: [],
        byCurrency: [
          {
            currency: 'EUR',
            orders: 1,
            takenCents: 4500,
            refundedCents: 0,
            netCents: 4500,
            byProduct: [
              createDashboardProduct({
                name: 'Euro Tee',
                units: 1,
                cents: 4500,
                bySize: [{ sizeId: 'M', units: 1, cents: 4500 }],
              }),
            ],
          },
          {
            currency: 'USD',
            orders: 1,
            takenCents: 4500,
            refundedCents: 0,
            netCents: 4500,
            byProduct: [
              createDashboardProduct({
                name: 'Dollar Tee',
                units: 1,
                cents: 4500,
                bySize: [{ sizeId: 'M', units: 1, cents: 4500 }],
              }),
            ],
          },
        ],
      })
    )
    renderAdminDashboardPage()

    expect(
      (await screen.findAllByText(formatPrice(4500, 'USD'))).length
    ).toBeGreaterThan(0)
    expect(
      screen.getAllByText(formatPrice(4500, 'EUR')).length
    ).toBeGreaterThan(0)
    expect(screen.queryByText(formatPrice(9000, 'EUR'))).not.toBeInTheDocument()
  })

  // #6022, #6023
  it('given no sales in the period, when the organiser views the dashboard, then the totals are zero and it says there were no sales', async () => {
    signedIn()
    seedDashboard(() =>
      createDashboard({
        orders: 0,
        takenCents: 0,
        refundedCents: 0,
        netCents: 0,
        byProduct: [],
      })
    )
    renderAdminDashboardPage()

    expect(await screen.findByText(copy.noSales)).toBeInTheDocument()
    expect(total(copy.orders)).toBe('0')
    expect(total(copy.net)).toBe(formatPrice(0, 'EUR'))
    expect(
      screen.queryByRole('table', { name: copy.bestSellersLabel })
    ).not.toBeInTheDocument()
  })

  // #6024
  it('given stock, when the organiser views the dashboard, then every product size shows what is left, with low and sold-out sizes marked', async () => {
    signedIn()
    seedDashboard(() =>
      createDashboard({
        stock: [
          createDashboardStock({ name: 'Harp Rashguard', sizeId: 'M' }),
          createDashboardStock({
            name: 'Harp Rashguard',
            sizeId: 'XL',
            available: 0,
            low: true,
            soldOut: true,
          }),
          createDashboardStock({
            name: 'Harp Shorts',
            sizeId: 'M',
            available: 5,
            low: true,
          }),
        ],
      })
    )
    renderAdminDashboardPage()

    const table = await screen.findByRole('table', { name: copy.stockLabel })
    const rows = within(table).getAllByTestId(
      MerchAdminDashboardTestIds.STOCK_ROW
    )
    expect(rows).toHaveLength(3)
    const status = (row: HTMLElement): string | null =>
      within(row).getByTestId(MerchAdminDashboardTestIds.STOCK_STATUS)
        .textContent
    expect(rows[0]).toHaveTextContent('20')
    expect(status(rows[0])).toBe(copy.inStock)
    expect(rows[1]).toHaveTextContent('XL')
    expect(status(rows[1])).toBe(copy.soldOut)
    expect(rows[2]).toHaveTextContent('Harp Shorts')
    expect(rows[2]).toHaveTextContent('5')
    expect(status(rows[2])).toBe(copy.low)
    expect(screen.getByText(copy.lowHint(5))).toBeInTheDocument()
  })

  // #6022: the API refuses dates before 2000 or after today, so the page says so instead of failing to load.
  it.each([
    ['before 2000', '1999-12-01', '1999-12-31'],
    ['after today', '2026-11-01', '2999-01-01'],
  ])(
    'given two dates %s, when the organiser enters them, then it says which dates it accepts and asks for nothing',
    async (_case, from, to) => {
      signedIn()
      const dashboard = seedDashboard(() => createDashboard())
      const { user } = renderAdminDashboardPage()
      await waitFor(() => expect(dashboard.calls).toHaveLength(1))

      await user.selectOptions(
        screen.getByLabelText(copy.periodLabel),
        copy.periods.CUSTOM
      )
      await user.type(screen.getByLabelText(copy.from), from)
      await user.type(screen.getByLabelText(copy.to), to)

      expect(await screen.findByText(copy.datesOutOfRange)).toBeInTheDocument()
      expect(dashboard.calls).toHaveLength(1)
      expect(screen.queryByText(copy.loadFailed)).not.toBeInTheDocument()
    }
  )

  // #6022, FR-026: figures are worked out fresh on each visit, never shown from a cache.
  it('given the organiser saw the dashboard, when they come back to it from another tab, then it asks again and shows the new figures', async () => {
    signedIn()
    let orders = 3
    const dashboard = seedDashboard(() => createDashboard({ orders }))
    // The app's five-minute cache: the test client's would hide a stale revisit.
    const { user } = renderAdminDashboardPage({ productionCache: true })
    await waitFor(() => expect(total(copy.orders)).toBe('3'))

    await user.click(screen.getByRole('link', { name: tabs.shop }))
    orders = 4
    await user.click(screen.getByRole('link', { name: tabs.dashboard }))

    await waitFor(() => expect(total(copy.orders)).toBe('4'))
    expect(dashboard.calls).toHaveLength(2)
  })

  it('given the dashboard fails to load, when the organiser retries, then it asks again', async () => {
    signedIn()
    seedDashboardError()
    const { user } = renderAdminDashboardPage()

    expect(await screen.findByText(copy.loadFailed)).toBeInTheDocument()
    const dashboard = seedDashboard(() => createDashboard({ orders: 7 }))
    await user.click(screen.getByRole('button', { name: /try again|retry/i }))

    await waitFor(() => expect(total(copy.orders)).toBe('7'))
    expect(dashboard.calls).toHaveLength(1)
  })

  // #9194: axe's scrollable-region-focusable. On a phone these tables scroll sideways and hold
  // no link or button, so their scroll box must take keyboard focus and carry a name.
  it('given sales and stock, when the organiser views the dashboard, then each table scrolls in a named region the keyboard can reach', async () => {
    signedIn()
    seedDashboard(() =>
      createDashboard({
        byProduct: [createDashboardProduct({ name: 'Harp Rashguard' })],
        stock: [createDashboardStock({ name: 'Harp Rashguard', sizeId: 'M' })],
      })
    )
    renderAdminDashboardPage()

    for (const name of [copy.bestSellersLabel, copy.stockLabel]) {
      // The section around it is a region of the same name; the scroll box is the one that takes focus.
      const table = await screen.findByRole('table', { name })
      const scrollBox = (await screen.findAllByRole('region', { name })).find(
        region => region.getAttribute('tabindex') === '0'
      )
      expect(scrollBox).toBeDefined()
      expect(scrollBox).toContainElement(table)
    }
  })
})
