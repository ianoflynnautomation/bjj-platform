import { http, HttpResponse } from 'msw'
import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { AdminTestIds } from '@/constants/adminDataTestIds'
import { PosTestIds } from '@/constants/posDataTestIds'
import {
  ALL_OFF,
  LAZY_PAGE,
  renderAdminRoute,
} from '@/features/admin/testing/admin-test-helpers'
import type { FeatureFlagsMap } from '@/features/feature-flags'
import {
  POS_ADMIN_API,
  seedTill,
} from '@/features/pos/testing/pos-test-helpers'
import { formatAmount } from '@/features/pos/utils/pos-format'
import { server } from '@/testing/msw/server'
import { signInAsStaff } from '@/testing/staff-session'
import {
  READER_ID,
  SALE_ID,
  TILL_DAY_ID,
  createSale,
  createSaleLine,
  createTillDay,
} from '@/testing/factories/pos.factory'
import type {
  CardPaymentCommand,
  CloseTillDayCommand,
  ReceiptCommand,
  SaleDto,
  StartSaleCommand,
} from '@/types/pos'

const POS_ON: FeatureFlagsMap = {
  ...ALL_OFF,
  Gym: true,
  Billing: true,
  PointOfSale: true,
}
const copy = uiContent.pos
const WATER = createSaleLine({
  kind: 'other',
  refId: 'c93000000000000000000001',
  description: 'Water',
  quantity: 2,
  unitPrice: 200,
  amount: 400,
  taxRate: 2300,
  taxAmount: 75,
  membershipId: null,
})

/** The sale the API answers with, changed by each step of a test. */
function seedSale(first: SaleDto): {
  set: (next: SaleDto) => void
  started: StartSaleCommand[]
} {
  let current = first
  const started: StartSaleCommand[] = []
  server.use(
    http.post(`${POS_ADMIN_API}/sale`, async ({ request }) => {
      started.push((await request.json()) as StartSaleCommand)
      return HttpResponse.json(current, { status: 201 })
    }),
    http.get(`${POS_ADMIN_API}/sale/:id`, () => HttpResponse.json(current))
  )
  return {
    set: (next): void => {
      current = next
    },
    started,
  }
}

async function openTill(): Promise<ReturnType<typeof userEvent.setup>> {
  const user = userEvent.setup()
  renderAdminRoute(paths.adminTill.path, POS_ON)
  await screen.findByTestId(PosTestIds.BUILDER, {}, LAZY_PAGE)
  return user
}

async function addLine(
  user: ReturnType<typeof userEvent.setup>,
  label: RegExp,
  quantity = '1'
): Promise<void> {
  const option = await screen.findByRole('option', { name: label })
  await user.selectOptions(screen.getByLabelText(copy.builder.item), option)
  const count = screen.getByLabelText(copy.builder.quantity)
  await user.clear(count)
  await user.type(count, quantity)
  await user.click(screen.getByTestId(PosTestIds.ADD_LINE))
}

async function chooseMember(
  user: ReturnType<typeof userEvent.setup>
): Promise<void> {
  const option = await screen.findByRole('option', { name: 'Aoife Byrne' })
  await user.selectOptions(screen.getByLabelText(copy.builder.member), option)
}

// ds-allow-hardcode:start: an issue number, not a colour
describe('Selling at the desk (#9250)', () => {
  // ds-allow-hardcode:end
  it('given front desk, when they sell a drop-in and two waters for cash, then the API works out the total with tax and the sale is paid by cash', async () => {
    signInAsStaff('FRONT_DESK')
    seedTill()
    const sale = createSale({
      lines: [createSaleLine(), WATER],
      taxTotal: 240,
      total: 2400,
    })
    const api = seedSale(sale)
    let paidCash = ''
    server.use(
      http.post(`${POS_ADMIN_API}/sale/:id/cash`, ({ params }) => {
        paidCash = String(params.id)
        const paid = {
          ...sale,
          state: 'completed' as const,
          method: 'cash' as const,
        }
        api.set(paid)
        return HttpResponse.json(paid)
      })
    )
    const user = await openTill()

    await chooseMember(user)
    await addLine(user, /^Drop-in/u)
    await addLine(user, /^Water/u, '2')
    await user.click(screen.getByTestId(PosTestIds.START))

    expect(await screen.findByTestId(PosTestIds.SALE_TOTAL)).toHaveTextContent(
      formatAmount(2400, 'EUR')
    )
    expect(api.started).toEqual([
      {
        locationId: sale.locationId,
        memberId: 'c10000000000000000000001',
        lines: [
          { kind: 'dropIn', refId: createSaleLine().refId, quantity: 1 },
          { kind: 'other', refId: WATER.refId, quantity: 2 },
        ],
      },
    ])
    await user.click(screen.getByTestId(PosTestIds.CASH))

    expect(await screen.findByTestId(PosTestIds.SALE_STATUS)).toHaveTextContent(
      'Paid by cash.'
    )
    expect(paidCash).toBe(SALE_ID)
  })

  it('given a reader, when the card is taken, then the till waits on the reader and shows the sale paid once the API says so', async () => {
    signInAsStaff('FRONT_DESK')
    seedTill()
    const sale = createSale()
    const api = seedSale(sale)
    let sent: CardPaymentCommand | null = null
    server.use(
      http.post(`${POS_ADMIN_API}/sale/:id/card`, async ({ request }) => {
        sent = (await request.json()) as CardPaymentCommand
        const waiting = {
          ...sale,
          state: 'awaitingReader' as const,
          readerId: READER_ID,
        }
        api.set({ ...waiting, state: 'completed', method: 'terminal' })
        return HttpResponse.json(waiting)
      })
    )
    const user = await openTill()
    await chooseMember(user)
    await addLine(user, /^Drop-in/u)
    await user.click(screen.getByTestId(PosTestIds.START))
    await user.click(await screen.findByTestId(PosTestIds.CARD))

    expect(await screen.findByTestId(PosTestIds.SALE_STATUS)).toHaveTextContent(
      'Waiting for the card on Front desk reader'
    )
    expect(sent).toEqual({ readerId: READER_ID })
    expect(
      await screen.findByText('Paid by card.', {}, { timeout: 4000 })
    ).toBeInTheDocument()
  })

  it('given the card was declined, when the API reopens the sale, then the desk is told and can take cash or cancel', async () => {
    signInAsStaff('FRONT_DESK')
    seedTill()
    seedSale(createSale({ failureCode: 'card_declined' }))
    const user = await openTill()
    await chooseMember(user)
    await addLine(user, /^Drop-in/u)
    await user.click(screen.getByTestId(PosTestIds.START))

    expect(await screen.findByTestId(PosTestIds.SALE_STATUS)).toHaveTextContent(
      'The card was declined (card_declined)'
    )
    expect(screen.getByTestId(PosTestIds.CASH)).toBeEnabled()
    expect(screen.getByTestId(PosTestIds.CANCEL)).toBeEnabled()
  })

  it('given Point of sale is off, when staff open the admin area, then there is no till', async () => {
    signInAsStaff('OWNER')
    renderAdminRoute(paths.adminTill.path, { ...ALL_OFF, Gym: true })

    await screen.findByTestId(AdminTestIds.TAB_OVERVIEW, {}, LAZY_PAGE)
    expect(screen.queryByTestId(AdminTestIds.TAB_TILL)).not.toBeInTheDocument()
    expect(screen.queryByTestId(PosTestIds.TILL)).not.toBeInTheDocument()
  })
})

// ds-allow-hardcode:start: an issue number, not a colour
describe('Selling to a member, and the receipt (#9252)', () => {
  // ds-allow-hardcode:end
  it('given a drop-in with no member chosen, when the desk starts the sale, then they are asked for the member and nothing is sent', async () => {
    signInAsStaff('FRONT_DESK')
    seedTill()
    const api = seedSale(createSale())
    const user = await openTill()

    await addLine(user, /^Drop-in/u)
    await user.click(screen.getByTestId(PosTestIds.START))

    expect(await screen.findByRole('alert')).toHaveTextContent(
      copy.builder.memberRequired
    )
    expect(api.started).toHaveLength(0)
  })

  it('given a paid sale, when the desk types an email, then the receipt is sent there', async () => {
    signInAsStaff('FRONT_DESK')
    seedTill()
    const paid = createSale({ state: 'completed', method: 'cash' })
    seedSale(paid)
    let sent: ReceiptCommand | null = null
    server.use(
      http.post(`${POS_ADMIN_API}/sale/:id/receipt`, async ({ request }) => {
        sent = (await request.json()) as ReceiptCommand
        return HttpResponse.json({ ...paid, receiptSentAt: paid.at })
      })
    )
    const user = await openTill()
    await chooseMember(user)
    await addLine(user, /^Drop-in/u)
    await user.click(screen.getByTestId(PosTestIds.START))

    const receipt = await screen.findByTestId(PosTestIds.RECEIPT)
    await user.type(
      within(receipt).getByLabelText(copy.sale.receiptEmail),
      'aoife.mam@example.test'
    )
    await user.click(
      within(receipt).getByRole('button', { name: copy.sale.sendReceipt })
    )

    expect(await screen.findByText(copy.sale.receiptSent)).toBeInTheDocument()
    expect(sent).toEqual({ email: 'aoife.mam@example.test' })
  })
})

// ds-allow-hardcode:start: an issue number, not a colour
describe('Closing the till (#9253)', () => {
  // ds-allow-hardcode:end
  it('given a manager, when they enter the float and the cash counted, then the till closes and shows the difference', async () => {
    signInAsStaff('MANAGER')
    seedTill()
    let sent: CloseTillDayCommand | null = null
    server.use(
      http.post(
        `${POS_ADMIN_API}/till-day/:id/close`,
        async ({ request, params }) => {
          expect(params.id).toBe(TILL_DAY_ID)
          sent = (await request.json()) as CloseTillDayCommand
          return HttpResponse.json(
            createTillDay({
              state: 'closed',
              openingFloat: 5000,
              expectedCash: 5800,
              cashCounted: 5750,
              difference: -50,
            })
          )
        }
      )
    )
    const user = userEvent.setup()
    renderAdminRoute(paths.adminTill.path, POS_ON)

    const close = await screen.findByTestId(PosTestIds.CLOSE, {}, LAZY_PAGE)
    expect(within(close).getByText('2 sales')).toBeInTheDocument()
    await user.type(within(close).getByLabelText(copy.close.float), '50.00')
    await user.type(within(close).getByLabelText(copy.close.counted), '57.50')
    await user.click(within(close).getByTestId(PosTestIds.CLOSE_SUBMIT))

    expect(
      await within(close).findByTestId(PosTestIds.CLOSE_RESULT)
    ).toHaveTextContent(`Closed. Difference ${formatAmount(50, 'EUR')} short.`)
    expect(sent).toEqual({ openingFloat: 5000, cashCounted: 5750, version: 3 })
  })

  it('given a sale still waiting on the reader, when a manager opens the till, then they are asked to finish it before closing', async () => {
    signInAsStaff('MANAGER')
    seedTill(undefined, createTillDay({ pendingSales: 1 }))
    renderAdminRoute(paths.adminTill.path, POS_ON)

    const close = await screen.findByTestId(PosTestIds.CLOSE, {}, LAZY_PAGE)
    expect(within(close).getByText(copy.close.pending)).toBeInTheDocument()
    expect(
      within(close).queryByTestId(PosTestIds.CLOSE_SUBMIT)
    ).not.toBeInTheDocument()
  })

  it('given front desk, when they open the till, then they can sell but not close the day', async () => {
    signInAsStaff('FRONT_DESK')
    seedTill()
    renderAdminRoute(paths.adminTill.path, POS_ON)

    await screen.findByTestId(PosTestIds.BUILDER, {}, LAZY_PAGE)
    await waitFor(() =>
      expect(screen.queryByTestId(PosTestIds.CLOSE)).not.toBeInTheDocument()
    )
    expect(screen.queryByTestId(PosTestIds.SETUP)).not.toBeInTheDocument()
  })
})
