import { http, HttpResponse } from 'msw'
import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { API_ROUTES } from '@/config/api-routes'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { AdminTestIds } from '@/constants/adminDataTestIds'
import { BillingTestIds } from '@/constants/billingDataTestIds'
import { GymTestIds } from '@/constants/gymDataTestIds'
import {
  ALL_OFF,
  LAZY_PAGE,
  renderAdminRoute,
} from '@/features/admin/testing/admin-test-helpers'
import type { FeatureFlagsMap } from '@/features/feature-flags'
import { server } from '@/testing/msw/server'
import { signInAsStaff } from '@/testing/staff-session'
import { testApiUrl } from '@/testing/seed-helpers'
import {
  createBillingHistory,
  createBillingSettings,
  createDiscount,
  createMyBilling,
  createPlanPage,
  createPublicPlan,
} from '@/testing/factories/billing.factory'
import {
  createGymPage,
  createMember,
  createMembership,
} from '@/testing/factories/gym.factory'
import {
  createLocation,
  createPaginatedLocations,
} from '@/testing/factories/location.factory'
import type {
  BillingRefundCommand,
  JoinCommand,
  SaveBillingSettingsCommand,
  SaveDiscountCommand,
} from '@/types/billing'
import { BOOTSTRAP_LOCATION_ID } from '@/types/organisation'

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

const BILLING_ON: FeatureFlagsMap = { ...ALL_OFF, Gym: true, Billing: true }
const copy = uiContent.billing
const SETUP_URL = 'https://checkout.stripe.com/c/pay/cs_test_setup_1'
const HOSTED_URL = 'https://checkout.stripe.com/c/pay/cs_test_pay_1'

const PLANS = testApiUrl(API_ROUTES.membershipPlans)
const JOIN = testApiUrl(API_ROUTES.join)
const LOCATION_FLAGS = testApiUrl(API_ROUTES.featureFlagsLocations)
const ME_BILLING = testApiUrl(API_ROUTES.meBilling)
const HISTORY = testApiUrl(`${API_ROUTES.billingAdmin}/member/:memberId`)
const REFUND = testApiUrl(
  `${API_ROUTES.billingAdmin}/payment/:paymentId/refund`
)
const DISCOUNTS = testApiUrl(`${API_ROUTES.billingAdmin}/discount`)
const SETTINGS = testApiUrl(`${API_ROUTES.billingAdmin}/settings/:locationId`)
const MEMBERS = testApiUrl(API_ROUTES.memberAdmin)
const MEMBERSHIPS = testApiUrl(API_ROUTES.membershipAdmin)
const ORG_LOCATIONS = testApiUrl(`${API_ROUTES.organisationAdmin}/location`)

const assign = vi.fn<(url: string) => void>()

function seedJoinable(): void {
  server.use(
    http.get(PLANS, () =>
      HttpResponse.json(createPlanPage([createPublicPlan()]))
    ),
    http.get(LOCATION_FLAGS, () =>
      HttpResponse.json({
        [BOOTSTRAP_LOCATION_ID]: { Gym: true, Billing: true },
      })
    )
  )
}

function captureJoin(): { body: JoinCommand | null } {
  const sent: { body: JoinCommand | null } = { body: null }
  server.use(
    http.post(JOIN, async ({ request }) => {
      sent.body = (await request.json()) as JoinCommand
      return HttpResponse.json(
        {
          payerId: 'c20000000000000000000001',
          memberIds: [],
          membershipIds: [],
          invoiceId: 'c40000000000000000000001',
          setupUrl: SETUP_URL,
        },
        { status: 201 }
      )
    })
  )
  return sent
}

async function fillPayer(
  user: ReturnType<typeof userEvent.setup>
): Promise<void> {
  const plan = await screen.findByTestId(
    BillingTestIds.JOIN_PLAN,
    {},
    LAZY_PAGE
  )
  await user.selectOptions(plan, createPublicPlan().id)
  await user.type(screen.getByLabelText(copy.join.payerName), 'Aoife Byrne')
  await user.type(
    screen.getByLabelText(copy.join.payerEmail),
    'aoife@example.test'
  )
  await user.type(
    screen.getByLabelText(copy.join.waiverSignedBy),
    'Aoife Byrne'
  )
}

beforeEach(() => {
  accountMsal.getAllAccounts.mockReturnValue([])
  vi.stubGlobal('location', { href: window.location.href, assign })
})

afterEach(() => {
  vi.unstubAllGlobals()
  assign.mockReset()
})

// ds-allow-hardcode:start: issue numbers, not colours
describe('Joining online (#9211)', () => {
  it('given Billing is on, when a visitor chooses a plan, signs the waiver and continues, then the join is sent and they go to the payment page', async () => {
    seedJoinable()
    const sent = captureJoin()
    const user = userEvent.setup()
    renderAdminRoute(paths.join.path, BILLING_ON)

    await fillPayer(user)
    expect(screen.getByText(/Sign-up fee/u)).toBeInTheDocument()
    await user.click(screen.getByTestId(BillingTestIds.JOIN_SUBMIT))

    await waitFor(() => expect(assign).toHaveBeenCalledWith(SETUP_URL))
    expect(sent.body).toMatchObject({
      locationId: BOOTSTRAP_LOCATION_ID,
      planId: createPublicPlan().id,
      payer: { name: 'Aoife Byrne', email: 'aoife@example.test' },
      members: [{ name: 'Aoife Byrne', self: true }],
      waiver: { signedBy: 'Aoife Byrne' },
    })
    expect(sent.body?.discountCode).toBeUndefined()
  })

  it('given the waiver is not signed, when the visitor continues, then nothing is sent and they are told what is missing', async () => {
    seedJoinable()
    const sent = captureJoin()
    const user = userEvent.setup()
    renderAdminRoute(paths.join.path, BILLING_ON)

    const plan = await screen.findByTestId(
      BillingTestIds.JOIN_PLAN,
      {},
      LAZY_PAGE
    )
    await user.selectOptions(plan, createPublicPlan().id)
    await user.type(screen.getByLabelText(copy.join.payerName), 'Aoife Byrne')
    await user.type(
      screen.getByLabelText(copy.join.payerEmail),
      'aoife@example.test'
    )
    await user.click(screen.getByTestId(BillingTestIds.JOIN_SUBMIT))

    expect(await screen.findByRole('alert')).toHaveTextContent(
      copy.join.invalid
    )
    expect(sent.body).toBeNull()
  })

  it('given Billing is off, when a visitor opens the join page, then it is not there', async () => {
    seedJoinable()
    renderAdminRoute(paths.join.path, { ...ALL_OFF, Gym: true })

    await waitFor(() =>
      expect(
        screen.queryByTestId(BillingTestIds.JOIN_FORM)
      ).not.toBeInTheDocument()
    )
  })
})

describe('The member insights notice when joining (#9324)', () => {
  it('#9324 given Member insights is on, when a visitor opens the join page, then they are told staff see a health label and how to opt out', async () => {
    seedJoinable()
    renderAdminRoute(paths.join.path, {
      ...BILLING_ON,
      Attendance: true,
      MemberInsights: true,
    })

    const notice = await screen.findByTestId(
      GymTestIds.INSIGHTS_NOTICE,
      {},
      LAZY_PAGE
    )
    expect(notice).toHaveTextContent(
      'worked out each night from attendance, bookings and payments'
    )
    expect(notice).toHaveTextContent(uiContent.gym.insightsNotice.optOut)
    expect(
      within(notice).getByRole('link', {
        name: uiContent.gym.insightsNotice.settingsLink,
      })
    ).toHaveAttribute('href', paths.memberSettings.getHref())
  })

  it('#9324 given Member insights is off, when a visitor opens the join page, then there is no notice', async () => {
    seedJoinable()
    renderAdminRoute(paths.join.path, BILLING_ON)

    await screen.findByTestId(BillingTestIds.JOIN_PLAN, {}, LAZY_PAGE)
    expect(
      screen.queryByTestId(GymTestIds.INSIGHTS_NOTICE)
    ).not.toBeInTheDocument()
  })
})

describe('Family billing (#9212)', () => {
  it('given a parent who does not train, when they add two children, then one join is sent with both children under them', async () => {
    seedJoinable()
    const sent = captureJoin()
    const user = userEvent.setup()
    renderAdminRoute(paths.join.path, BILLING_ON)

    await fillPayer(user)
    await user.click(screen.getByTestId(BillingTestIds.JOIN_SELF))
    await user.click(screen.getByTestId(BillingTestIds.JOIN_ADD_CHILD))
    await user.click(screen.getByTestId(BillingTestIds.JOIN_ADD_CHILD))
    const [first, second] = screen.getAllByTestId(BillingTestIds.JOIN_CHILD)
    await user.type(
      within(first).getByLabelText(copy.join.childName),
      'Cian Byrne'
    )
    await user.type(
      within(first).getByLabelText(copy.join.childDob),
      '2016-04-02'
    )
    await user.type(
      within(second).getByLabelText(copy.join.childName),
      'Niamh Byrne'
    )
    await user.type(
      within(second).getByLabelText(copy.join.childDob),
      '2018-09-12'
    )
    await user.click(screen.getByTestId(BillingTestIds.JOIN_SUBMIT))

    await waitFor(() => expect(assign).toHaveBeenCalledWith(SETUP_URL))
    expect(sent.body?.members).toEqual([
      { name: 'Cian Byrne', dateOfBirth: '2016-04-02', self: false },
      { name: 'Niamh Byrne', dateOfBirth: '2018-09-12', self: false },
    ])
  })
})

describe('Discounts (#9213)', () => {
  it('given a discount code, when the visitor joins, then the code is sent', async () => {
    seedJoinable()
    const sent = captureJoin()
    const user = userEvent.setup()
    renderAdminRoute(paths.join.path, BILLING_ON)

    await fillPayer(user)
    await user.type(screen.getByLabelText(copy.join.discountCode), 'spring10')
    await user.click(screen.getByTestId(BillingTestIds.JOIN_SUBMIT))

    await waitFor(() => expect(sent.body?.discountCode).toBe('spring10'))
  })

  it('given an unknown code, when the API refuses it, then the visitor is told and stays on the page', async () => {
    seedJoinable()
    server.use(
      http.post(JOIN, () =>
        HttpResponse.json(
          {
            type: 'urn:bjjeire:validation',
            status: 400,
            errors: [
              {
                field: 'DiscountCode',
                message: 'x',
                errorCode: 'DISCOUNT_UNKNOWN',
              },
            ],
          },
          { status: 400 }
        )
      )
    )
    const user = userEvent.setup()
    renderAdminRoute(paths.join.path, BILLING_ON)

    await fillPayer(user)
    await user.type(screen.getByLabelText(copy.join.discountCode), 'nope')
    await user.click(screen.getByTestId(BillingTestIds.JOIN_SUBMIT))

    expect(await screen.findByRole('alert')).toHaveTextContent(
      copy.join.errors.DISCOUNT_UNKNOWN
    )
    expect(assign).not.toHaveBeenCalled()
  })

  it('given an owner, when they add a percentage discount, then it is sent in basis points', async () => {
    signInAsStaff('OWNER')
    let saved: SaveDiscountCommand | null = null
    server.use(
      http.get(DISCOUNTS, () => HttpResponse.json([createDiscount()])),
      http.post(DISCOUNTS, async ({ request }) => {
        saved = (await request.json()) as SaveDiscountCommand
        return HttpResponse.json(createDiscount({ name: 'Student' }), {
          status: 201,
        })
      }),
      http.get(ORG_LOCATIONS, () =>
        HttpResponse.json(createPaginatedLocations([createLocation()]))
      ),
      http.get(SETTINGS, () => HttpResponse.json(createBillingSettings()))
    )
    const user = userEvent.setup()
    renderAdminRoute(paths.adminBilling.path, BILLING_ON)

    const row = await screen.findByTestId(
      BillingTestIds.DISCOUNT_ROW,
      {},
      LAZY_PAGE
    )
    expect(row).toHaveTextContent(
      'Spring offer (SPRING10): 10% off, for 2 periods'
    )
    await user.type(screen.getByLabelText(copy.admin.discountName), 'Student')
    await user.type(screen.getByLabelText(copy.admin.discountValue), '15')
    await user.click(screen.getByTestId(BillingTestIds.DISCOUNT_SAVE))

    await waitFor(() =>
      expect(saved).toMatchObject({
        name: 'Student',
        kind: 'percent',
        value: 1500,
        active: true,
      })
    )
    expect(screen.getByTestId(AdminTestIds.TAB_BILLING)).toBeInTheDocument()
  })
})

describe('Billing rules (T108)', () => {
  it('given an owner, when they change the retry days and methods, then the rules are saved', async () => {
    signInAsStaff('OWNER')
    let saved: SaveBillingSettingsCommand | null = null
    server.use(
      http.get(DISCOUNTS, () => HttpResponse.json([])),
      http.get(ORG_LOCATIONS, () =>
        HttpResponse.json(createPaginatedLocations([createLocation()]))
      ),
      http.get(SETTINGS, () => HttpResponse.json(createBillingSettings())),
      http.put(SETTINGS, async ({ request }) => {
        saved = (await request.json()) as SaveBillingSettingsCommand
        return HttpResponse.json(
          createBillingSettings({ ...saved, version: 1 })
        )
      })
    )
    const user = userEvent.setup()
    renderAdminRoute(paths.adminBilling.path, BILLING_ON)

    const days = await screen.findByLabelText(
      copy.admin.retryDays,
      {},
      LAZY_PAGE
    )
    await user.clear(days)
    await user.type(days, '2, 4')
    await user.click(screen.getByLabelText(copy.methods.sepaDebit))
    await user.click(screen.getByTestId(BillingTestIds.SETTINGS_SAVE))

    expect(
      await screen.findByTestId(BillingTestIds.SETTINGS_SAVED)
    ).toBeInTheDocument()
    expect(saved).toMatchObject({
      retryDays: [2, 4],
      methods: ['card', 'wallet', 'sepaDebit'],
    })
  })

  it('given a manager, when they open billing, then they manage discounts but not the rules', async () => {
    signInAsStaff('MANAGER')
    server.use(http.get(DISCOUNTS, () => HttpResponse.json([])))
    renderAdminRoute(paths.adminBilling.path, BILLING_ON)

    expect(
      await screen.findByText(copy.admin.ownerOnly, {}, LAZY_PAGE)
    ).toBeInTheDocument()
    expect(
      screen.queryByTestId(BillingTestIds.SETTINGS)
    ).not.toBeInTheDocument()
  })
})

describe('Billing history and refunds (#9215)', () => {
  function seedMember(): void {
    server.use(
      http.get(`${MEMBERS}/:id`, () => HttpResponse.json(createMember())),
      http.get(MEMBERSHIPS, () =>
        HttpResponse.json(
          createGymPage([createMembership({ billingMode: 'processor' })])
        )
      ),
      http.get(LOCATION_FLAGS, () =>
        HttpResponse.json({
          [BOOTSTRAP_LOCATION_ID]: { Gym: true, Billing: true },
        })
      ),
      http.get(HISTORY, () => HttpResponse.json(createBillingHistory()))
    )
  }

  it('given a manager, when they open a member, then they see invoices, attempts and payments, and can refund part of one', async () => {
    signInAsStaff('MANAGER')
    seedMember()
    let refunded: BillingRefundCommand | null = null
    server.use(
      http.post(REFUND, async ({ request }) => {
        refunded = (await request.json()) as BillingRefundCommand
        return HttpResponse.json({}, { status: 201 })
      })
    )
    const user = userEvent.setup()
    renderAdminRoute(paths.adminMember.getHref(createMember().id), BILLING_ON)

    const history = await screen.findByTestId(
      BillingTestIds.HISTORY,
      {},
      LAZY_PAGE
    )
    const invoice = within(history).getByTestId(BillingTestIds.INVOICE)
    expect(invoice).toHaveTextContent('Loyalty')
    expect(invoice).toHaveTextContent('expired_card')
    expect(invoice).toHaveTextContent('€79.00')
    expect(invoice).toHaveTextContent('1 Jul 2026: Paid')
    expect(
      within(history).getByTestId(BillingTestIds.PAYMENT_ROW)
    ).toHaveTextContent('Card')
    await user.click(screen.getByTestId(BillingTestIds.REFUND_OPEN))
    await user.type(screen.getByLabelText(copy.history.refundAmount), '1000')
    await user.click(screen.getByTestId(BillingTestIds.REFUND_SUBMIT))

    expect(
      await screen.findByTestId(BillingTestIds.REFUND_DONE)
    ).toBeInTheDocument()
    expect(refunded).toEqual({ amount: 1000 })
  })

  it('given a coach, when they open a member, then no billing is shown', async () => {
    signInAsStaff('COACH')
    seedMember()
    renderAdminRoute(paths.adminMember.getHref(createMember().id), BILLING_ON)

    await screen.findByText(createMember().name, {}, LAZY_PAGE)
    expect(screen.queryByTestId(BillingTestIds.HISTORY)).not.toBeInTheDocument()
  })

  it('given a signed-in payer with a past-due invoice, when they open their billing, then they see it and can pay it now', async () => {
    accountMsal.getAllAccounts.mockReturnValue([{ username: 'aoife' }])
    server.use(
      http.get(ME_BILLING, () => HttpResponse.json(createMyBilling())),
      http.post(`${ME_BILLING}/invoice/:invoiceId/pay`, () =>
        HttpResponse.json({ url: HOSTED_URL })
      )
    )
    const user = userEvent.setup()
    renderAdminRoute(paths.memberBilling.path, BILLING_ON)

    const invoice = await screen.findByTestId(
      BillingTestIds.INVOICE,
      {},
      LAZY_PAGE
    )
    expect(invoice).toHaveTextContent(copy.invoice.status.pastDue)
    expect(screen.getByTestId(BillingTestIds.MY_METHOD)).toHaveTextContent(
      'Card'
    )
    await user.click(within(invoice).getByTestId(BillingTestIds.PAY_NOW))

    await waitFor(() => expect(assign).toHaveBeenCalledWith(HOSTED_URL))
  })
})
// ds-allow-hardcode:end
