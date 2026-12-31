import { screen, within } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { AdminTestIds } from '@/constants/adminDataTestIds'
import {
  CompetitionAdminCancelTestIds,
  CompetitionAdminSignUpsTestIds,
  CompetitionAdminTestIds,
} from '@/constants/competitionDataTestIds'
import { MerchAdminOrderTestIds } from '@/constants/merchDataTestIds'
import { OrganisationTestIds } from '@/constants/organisationDataTestIds'
import {
  LAZY_PAGE,
  renderAdminRoute,
  seedCompetitionSummary,
  seedOrderSummary,
  seedSignUpsAwaitingPayment,
} from '@/features/admin/testing/admin-test-helpers'
import {
  seedAdminCompetition,
  seedAdminCompetitions,
  seedAdminRegistrations,
} from '@/features/competition-admin/testing/competition-admin-test-helpers'
import { seedAdminOrders } from '@/features/merch-admin/testing/merch-admin-test-helpers'
import {
  createCompetition,
  createCompetitionSummary,
} from '@/testing/factories/competition.factory'
import {
  createAdminOrder,
  createOrderAdminSummary,
} from '@/testing/factories/order.factory'
import {
  createAdminRegistration,
  createCompetitionAdminSummary,
} from '@/testing/factories/registration.factory'
import { signInAsStaff } from '@/testing/staff-session'
import type { StaffRole } from '@/types/staff'

const { tabs } = uiContent.admin

async function tabNames(): Promise<(string | null)[]> {
  const nav = await screen.findByRole(
    'navigation',
    { name: tabs.label },
    LAZY_PAGE
  )
  return within(nav)
    .getAllByRole('link')
    .map(link => link.textContent)
}

// #9103, FR-001a: the tabs follow the staff role; the API's refusal is the rule, the screens only stop offering it.
describe('admin area by staff role', () => {
  it.each<{ role: StaffRole; expected: string[] }>([
    {
      role: 'OWNER',
      expected: [
        tabs.overview,
        tabs.competitions,
        tabs.shop,
        tabs.accounts,
        tabs.locations,
        tabs.sales,
        tabs.payments,
        tabs.staff,
        tabs.features,
      ],
    },
    {
      role: 'MANAGER',
      expected: [
        tabs.overview,
        tabs.competitions,
        tabs.shop,
        tabs.locations,
        tabs.sales,
      ],
    },
    { role: 'COACH', expected: [tabs.overview, tabs.competitions] },
    { role: 'FRONT_DESK', expected: [tabs.overview, tabs.shop] },
  ])(
    'given a $role, when the admin area opens, then only the tabs the role covers are shown',
    async ({ role, expected }) => {
      signInAsStaff(role)
      seedOrderSummary(createOrderAdminSummary())
      seedCompetitionSummary(createCompetitionAdminSummary())

      renderAdminRoute(paths.admin.path)

      expect(await tabNames()).toEqual(expected)
    }
  )

  it.each<{ role: StaffRole; route: string }>([
    { role: 'COACH', route: paths.adminShop.path },
    { role: 'COACH', route: paths.adminShopDashboard.path },
    { role: 'FRONT_DESK', route: paths.adminCompetitions.path },
    { role: 'MANAGER', route: paths.adminStaff.path },
    { role: 'MANAGER', route: paths.adminAccounts.path },
  ])(
    'given a $role, when they open $route, then the page says it is not allowed',
    async ({ role, route }) => {
      signInAsStaff(role)

      renderAdminRoute(route)

      expect(
        await screen.findByTestId(AdminTestIds.NOT_ALLOWED, {}, LAZY_PAGE)
      ).toHaveTextContent(uiContent.staff.notAllowed.message)
    }
  )

  // #9106, #9205: the API refuses the feature switches under support access.
  it('given an operator under support access, when the admin area opens, then the Features tab is not offered', async () => {
    signInAsStaff('OWNER', { support: true })
    seedOrderSummary(createOrderAdminSummary())
    seedCompetitionSummary(createCompetitionAdminSummary())

    renderAdminRoute(paths.admin.path)

    const names = await tabNames()
    expect(names).toContain(tabs.staff)
    expect(names).not.toContain(tabs.features)
  })

  it('given an operator under support access, when they open the features page, then it says it is not allowed', async () => {
    signInAsStaff('OWNER', { support: true })

    renderAdminRoute(paths.adminFeatures.path)

    expect(
      await screen.findByTestId(AdminTestIds.NOT_ALLOWED, {}, LAZY_PAGE)
    ).toBeInTheDocument()
  })

  it('given a coach, when the overview opens, then no money figure is asked for and the tabs are pointed to', async () => {
    signInAsStaff('COACH')
    const shop = seedOrderSummary(createOrderAdminSummary())
    const competitions = seedCompetitionSummary(createCompetitionAdminSummary())

    renderAdminRoute(paths.admin.path)

    expect(
      await screen.findByText(uiContent.staff.overview.roleNote, {}, LAZY_PAGE)
    ).toBeInTheDocument()
    expect(screen.queryByTestId(AdminTestIds.COUNT)).not.toBeInTheDocument()
    expect(shop.urls).toHaveLength(0)
    expect(competitions.urls).toHaveLength(0)
  })

  it('given front desk, when the shop opens, then they see the orders and no product tools', async () => {
    signInAsStaff('FRONT_DESK')
    seedAdminOrders([])

    renderAdminRoute(paths.adminShop.path)

    expect(
      await screen.findByTestId(MerchAdminOrderTestIds.FILTER, {}, LAZY_PAGE)
    ).toBeInTheDocument()
    expect(
      screen.queryByTestId(MerchAdminOrderTestIds.TABS)
    ).not.toBeInTheDocument()
  })

  it('given front desk, when the orders list opens, then a paid order offers dispatch and no refund', async () => {
    signInAsStaff('FRONT_DESK')
    seedAdminOrders([createAdminOrder({ status: 'CONFIRMED' })])

    renderAdminRoute(paths.adminShop.path)

    expect(
      await screen.findByTestId(MerchAdminOrderTestIds.ROW, {}, LAZY_PAGE)
    ).toBeInTheDocument()
    expect(
      screen.getByRole('heading', { level: 1, name: tabs.shop })
    ).toBeInTheDocument()
    expect(
      screen.getByRole('button', { name: uiContent.merchAdmin.orders.dispatch })
    ).toBeInTheDocument()
    expect(
      screen.queryByRole('button', { name: uiContent.merchAdmin.orders.refund })
    ).not.toBeInTheDocument()
  })

  it('given a coach, when the competitions list opens, then there is no create form', async () => {
    signInAsStaff('COACH')
    seedAdminCompetitions([
      createCompetitionSummary({ id: 'coach-competition' }),
    ])

    renderAdminRoute(paths.adminCompetitions.path)

    expect(
      await screen.findByTestId(CompetitionAdminTestIds.LIST, {}, LAZY_PAGE)
    ).toBeInTheDocument()
    expect(
      screen.getByRole('link', {
        name: new RegExp(uiContent.competitionAdmin.list.openLink),
      })
    ).toBeInTheDocument()
    expect(
      screen.queryByTestId(CompetitionAdminTestIds.FORM)
    ).not.toBeInTheDocument()
  })

  it('given a coach, when a competition opens, then its sign-ups show with no edit form, cancel, move or refund', async () => {
    signInAsStaff('COACH')
    seedAdminCompetition(
      createCompetition({ id: 'coach-competition', status: 'PUBLISHED' })
    )
    seedAdminRegistrations('coach-competition', [createAdminRegistration()])

    renderAdminRoute(paths.adminCompetition.getHref('coach-competition'))

    expect(
      await screen.findByTestId(
        CompetitionAdminSignUpsTestIds.ROW,
        {},
        LAZY_PAGE
      )
    ).toBeInTheDocument()
    expect(
      screen.queryByTestId(CompetitionAdminTestIds.FORM)
    ).not.toBeInTheDocument()
    expect(
      screen.queryByTestId(CompetitionAdminCancelTestIds.BUTTON)
    ).not.toBeInTheDocument()
    expect(
      screen.queryByTestId(CompetitionAdminSignUpsTestIds.ROW_MOVE)
    ).not.toBeInTheDocument()
    expect(
      screen.queryByTestId(CompetitionAdminSignUpsTestIds.ROW_CANCEL)
    ).not.toBeInTheDocument()
  })

  // #9107
  it('given a coach, when sign-ups arrive with no profile or amount, then the row shows the division and payment status and no price', async () => {
    signInAsStaff('COACH')
    seedAdminCompetition(
      createCompetition({ id: 'coach-competition', status: 'PUBLISHED' })
    )
    seedAdminRegistrations('coach-competition', [
      createAdminRegistration({
        email: undefined,
        phone: undefined,
        dateOfBirth: undefined,
        gender: undefined,
        belt: undefined,
        amountCents: undefined,
        applicationFeeCents: undefined,
      }),
    ])

    renderAdminRoute(paths.adminCompetition.getHref('coach-competition'))

    const status = await screen.findByTestId(
      CompetitionAdminSignUpsTestIds.ROW_STATUS,
      {},
      LAZY_PAGE
    )
    expect(status).toHaveTextContent(
      uiContent.competitionAdmin.signUps.payments.PAID
    )
    expect(status.textContent).not.toMatch(/€|NaN|free|·/i)
  })

  // #9107
  it('given a coach, when sign-ups awaiting payment arrive with no amounts, then the list has no entry fee column', async () => {
    signInAsStaff('COACH')
    seedSignUpsAwaitingPayment([
      createAdminRegistration({
        displayName: 'Ciaran Byrne',
        amountCents: undefined,
        status: 'AWAITING_PAYMENT',
      }),
    ])

    renderAdminRoute(paths.adminSignUpsAwaitingPayment.path)

    expect(
      await screen.findByTestId(
        AdminTestIds.AWAITING_PAYMENT_ROW,
        {},
        LAZY_PAGE
      )
    ).toHaveTextContent('Ciaran Byrne')
    expect(
      screen.queryByRole('columnheader', {
        name: uiContent.admin.awaitingPayment.amountColumn,
      })
    ).not.toBeInTheDocument()
  })

  // #9107
  it('given front desk, when orders arrive with no amounts, then the list shows items and delivery with no total column', async () => {
    signInAsStaff('FRONT_DESK')
    const order = createAdminOrder({ status: 'CONFIRMED' })
    seedAdminOrders([
      {
        ...order,
        itemsCents: undefined,
        deliveryCents: undefined,
        totalCents: undefined,
        email: undefined,
      },
    ])

    renderAdminRoute(paths.adminShop.path)

    const row = await screen.findByTestId(
      MerchAdminOrderTestIds.ROW,
      {},
      LAZY_PAGE
    )
    expect(row).toHaveTextContent(order.lines[0].productName)
    expect(row.textContent).not.toMatch(/€|NaN/)
    expect(
      screen.queryByRole('columnheader', {
        name: uiContent.merchAdmin.orders.totalColumn,
      })
    ).not.toBeInTheDocument()
  })

  it('given a manager, when Locations opens, then their locations are listed with no add, edit or close', async () => {
    signInAsStaff('MANAGER')

    renderAdminRoute(paths.adminLocations.path)

    expect(
      await screen.findByTestId(OrganisationTestIds.ROW, {}, LAZY_PAGE)
    ).toBeInTheDocument()
    expect(
      screen.queryByTestId(OrganisationTestIds.EDIT)
    ).not.toBeInTheDocument()
    expect(
      screen.queryByTestId(OrganisationTestIds.CLOSE)
    ).not.toBeInTheDocument()
    expect(
      screen.queryByTestId(OrganisationTestIds.FORM)
    ).not.toBeInTheDocument()
  })
})
