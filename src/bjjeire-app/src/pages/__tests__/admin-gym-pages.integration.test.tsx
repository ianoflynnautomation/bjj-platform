import { http, HttpResponse } from 'msw'
import { screen, waitFor, within } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { API_ROUTES } from '@/config/api-routes'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { AdminTestIds } from '@/constants/adminDataTestIds'
import { GymTestIds } from '@/constants/gymDataTestIds'
import {
  ALL_OFF,
  LAZY_PAGE,
  renderAdminRoute,
} from '@/features/admin/testing/admin-test-helpers'
import { server } from '@/testing/msw/server'
import { signInAsStaff } from '@/testing/staff-session'
import { testApiUrl } from '@/testing/seed-helpers'
import {
  createClassSession,
  createGymPage,
  createMember,
  createMembership,
  createMembershipPlan,
  createTimetableClass,
} from '@/testing/factories/gym.factory'
import {
  CLASS_AT,
  createAttendance,
} from '@/testing/factories/attendance.factory'
import { formatDublinDateTime } from '@/utils/dublin-time'
import { KioskTestIds } from '@/constants/kioskDataTestIds'
import type { FeatureFlagsMap } from '@/features/feature-flags'
import type { RecordPaymentCommand } from '@/types/gym'

const DUBLIN = 'bbbbbbbbbbbbbbbbbbbbbbbb'
const GYM_ON: FeatureFlagsMap = { ...ALL_OFF, Gym: true }
const copy = uiContent.gym
const { tabs } = uiContent.admin

const MEMBERS = testApiUrl(API_ROUTES.memberAdmin)
const PLANS = testApiUrl(API_ROUTES.membershipPlanAdmin)
const MEMBERSHIPS = testApiUrl(API_ROUTES.membershipAdmin)
const CLASSES = testApiUrl(`${API_ROUTES.timetableAdmin}/class`)
const SESSIONS = testApiUrl(`${API_ROUTES.timetableAdmin}/session`)
const LOCATIONS = testApiUrl(API_ROUTES.featureFlagsLocations)

const aoife = createMember()
const sean = createMember({
  id: 'c10000000000000000000002',
  name: 'Sean Walsh',
  email: 'sean.walsh@example.test',
})

function seedMembers(): void {
  server.use(
    http.get(MEMBERS, ({ request }) => {
      const unpaid = new URL(request.url).searchParams.get('unpaid') === 'true'
      return HttpResponse.json(createGymPage(unpaid ? [sean] : [aoife, sean]))
    })
  )
}

function seedPlans(): void {
  server.use(
    http.get(PLANS, () =>
      HttpResponse.json(createGymPage([createMembershipPlan()]))
    )
  )
}

function seedTimetable(): void {
  server.use(
    http.get(CLASSES, () =>
      HttpResponse.json(createGymPage([createTimetableClass()]))
    ),
    http.get(SESSIONS, ({ request }) => {
      const locationId = new URL(request.url).searchParams.get('locationId')
      if (locationId !== DUBLIN) {
        return HttpResponse.json(
          { type: 'urn:bjjeire:bad-request' },
          { status: 400 }
        )
      }
      return HttpResponse.json([createClassSession()])
    })
  )
}

function seedMember(billing: boolean, holdLocations?: Promise<void>): void {
  const membership = createMembership()
  server.use(
    http.get(`${MEMBERS}/${aoife.id}`, () => HttpResponse.json(aoife)),
    http.get(MEMBERSHIPS, () => HttpResponse.json(createGymPage([membership]))),
    http.get(LOCATIONS, async () => {
      if (holdLocations !== undefined) {
        await holdLocations
      }
      return HttpResponse.json({
        [DUBLIN]: { Gym: true, Billing: billing },
      })
    })
  )
}

describe('admin gym pages', () => {
  it('given Gym is off, when an owner opens members, then the list and the gym tabs stay hidden', async () => {
    signInAsStaff('OWNER')
    seedMembers()

    renderAdminRoute(paths.adminMembers.path, ALL_OFF)

    await screen.findByTestId(AdminTestIds.ROOT, {}, LAZY_PAGE)
    expect(screen.queryByTestId(GymTestIds.MEMBERS)).not.toBeInTheDocument()
    expect(
      screen.queryByRole('link', { name: tabs.members })
    ).not.toBeInTheDocument()
    expect(
      screen.queryByRole('link', { name: tabs.plans })
    ).not.toBeInTheDocument()
    expect(
      screen.queryByRole('link', { name: tabs.timetable })
    ).not.toBeInTheDocument()
  })

  it('given Gym is on, when an owner opens members, then the names are listed and the gym tabs are shown', async () => {
    signInAsStaff('OWNER')
    seedMembers()

    renderAdminRoute(paths.adminMembers.path, GYM_ON)

    const list = await screen.findByTestId(GymTestIds.MEMBERS, {}, LAZY_PAGE)
    expect(await within(list).findByText(aoife.name)).toBeInTheDocument()
    expect(within(list).getByText(sean.name)).toBeInTheDocument()
    expect(screen.getByRole('link', { name: tabs.members })).toBeInTheDocument()
    expect(screen.getByRole('link', { name: tabs.plans })).toBeInTheDocument()
    expect(
      screen.getByRole('link', { name: tabs.timetable })
    ).toBeInTheDocument()
  })

  it('given Gym is on, when a coach opens members, then plans and the timetable are not offered', async () => {
    signInAsStaff('COACH')
    seedMembers()

    renderAdminRoute(paths.adminMembers.path, GYM_ON)

    await screen.findByTestId(GymTestIds.MEMBERS, {}, LAZY_PAGE)
    expect(screen.getByRole('link', { name: tabs.members })).toBeInTheDocument()
    expect(
      screen.queryByRole('link', { name: tabs.plans })
    ).not.toBeInTheDocument()
    expect(
      screen.queryByRole('link', { name: tabs.timetable })
    ).not.toBeInTheDocument()
  })

  it('given Gym is on, when an owner opens unpaid members, then only the unpaid member is listed', async () => {
    signInAsStaff('OWNER')
    seedMembers()

    const { user } = renderAdminRoute(paths.adminMembers.path, GYM_ON)

    await screen.findByText(aoife.name, {}, LAZY_PAGE)
    await user.click(screen.getByTestId(GymTestIds.UNPAID))

    await waitFor(() => {
      expect(screen.queryByText(aoife.name)).not.toBeInTheDocument()
    })
    expect(screen.getByText(sean.name)).toBeInTheDocument()
  })

  it('given Gym is on, when an owner opens plans, then the plan is listed', async () => {
    signInAsStaff('OWNER')
    seedPlans()

    renderAdminRoute(paths.adminPlans.path, GYM_ON)

    const plans = await screen.findByTestId(GymTestIds.PLANS, {}, LAZY_PAGE)
    expect(await within(plans).findByText('Monthly')).toBeInTheDocument()
  })

  it('given Gym is on, when a coach opens plans, then the page is not allowed', async () => {
    signInAsStaff('COACH')
    seedPlans()

    renderAdminRoute(paths.adminPlans.path, GYM_ON)

    expect(
      await screen.findByTestId(AdminTestIds.NOT_ALLOWED, {}, LAZY_PAGE)
    ).toBeInTheDocument()
    expect(screen.queryByTestId(GymTestIds.PLANS)).not.toBeInTheDocument()
  })

  it('given Gym is on, when an owner opens the timetable, then the class and its session are listed', async () => {
    signInAsStaff('OWNER')
    seedTimetable()

    renderAdminRoute(paths.adminTimetable.path, GYM_ON)

    const timetable = await screen.findByTestId(
      GymTestIds.TIMETABLE,
      {},
      LAZY_PAGE
    )
    expect(await within(timetable).findByText('Sunday Gi')).toBeInTheDocument()
    expect(
      await within(timetable).findByTestId(GymTestIds.SESSION_ROW)
    ).toHaveTextContent('2026-05-31T18:00:00Z')
  })

  it('given the location switches have not loaded, when an owner opens the member, then the hand payment form stays hidden', async () => {
    signInAsStaff('OWNER')
    let releaseLocations = (): void => {}
    const locationsReady = new Promise<void>(resolve => {
      releaseLocations = resolve
    })
    seedMember(false, locationsReady)

    renderAdminRoute(paths.adminMember.getHref(aoife.id), GYM_ON)

    await screen.findByText(aoife.name, {}, LAZY_PAGE)
    expect(
      screen.queryByTestId(GymTestIds.PAYMENT_FORM)
    ).not.toBeInTheDocument()

    releaseLocations()
    expect(
      await screen.findByTestId(GymTestIds.PAYMENT_FORM)
    ).toBeInTheDocument()
  })

  it('given Billing is off at the member location, when an owner opens the member, then the hand payment form is shown and no card is offered', async () => {
    signInAsStaff('OWNER')
    seedMember(false)

    renderAdminRoute(paths.adminMember.getHref(aoife.id), GYM_ON)

    const form = await screen.findByTestId(
      GymTestIds.PAYMENT_FORM,
      {},
      LAZY_PAGE
    )
    expect(form).toHaveTextContent(copy.member.payment.intro)
    expect(
      within(form).queryByRole('option', { name: 'Card' })
    ).not.toBeInTheDocument()
    expect(
      within(form).getByRole('option', {
        name: copy.member.payment.methods.cash,
      })
    ).toBeInTheDocument()
  })

  it('given Billing is on at the member location, when an owner opens the member, then the hand payment form stays hidden', async () => {
    signInAsStaff('OWNER')
    seedMember(true)

    renderAdminRoute(paths.adminMember.getHref(aoife.id), GYM_ON)

    expect(
      await screen.findByTestId(GymTestIds.MEMBER, {}, LAZY_PAGE)
    ).toHaveTextContent(aoife.name)
    await waitFor(() => {
      expect(
        screen.queryByTestId(GymTestIds.PAYMENT_FORM)
      ).not.toBeInTheDocument()
    })
  })

  it('given Billing is off, when a coach opens the member, then the hand payment form stays hidden', async () => {
    signInAsStaff('COACH')
    seedMember(false)

    renderAdminRoute(paths.adminMember.getHref(aoife.id), GYM_ON)

    await screen.findByText(aoife.name, {}, LAZY_PAGE)
    expect(
      screen.queryByTestId(GymTestIds.PAYMENT_FORM)
    ).not.toBeInTheDocument()
  })

  it('given Billing is off, when the front desk opens the member, then the hand payment form is shown', async () => {
    signInAsStaff('FRONT_DESK')
    seedMember(false)

    renderAdminRoute(paths.adminMember.getHref(aoife.id), GYM_ON)

    expect(
      await screen.findByTestId(GymTestIds.PAYMENT_FORM, {}, LAZY_PAGE)
    ).toBeInTheDocument()
  })

  // #9220. The member's page shows each class once.
  it('given Attendance is on, when a coach opens the member, then their attendance names the class', async () => {
    signInAsStaff('COACH')
    seedMember(false)
    server.use(
      http.get(testApiUrl(API_ROUTES.attendanceAdmin), ({ request }) =>
        HttpResponse.json(
          createGymPage(
            new URL(request.url).searchParams.get('memberId') === aoife.id
              ? [createAttendance()]
              : []
          )
        )
      )
    )

    renderAdminRoute(paths.adminMember.getHref(aoife.id), {
      ...GYM_ON,
      Attendance: true,
    })

    const history = await screen.findByTestId(
      KioskTestIds.MEMBER_ATTENDANCE,
      {},
      LAZY_PAGE
    )
    const rows = await within(history).findAllByRole('listitem')
    expect(rows).toHaveLength(1)
    expect(rows[0]).toHaveTextContent(
      `Fundamentals, ${formatDublinDateTime(CLASS_AT)}`
    )
  })

  it('given Billing is off, when an owner records cash, then the payment is sent with no card secret', async () => {
    signInAsStaff('OWNER')
    seedMember(false)
    const posts: RecordPaymentCommand[] = []
    server.use(
      http.post(`${MEMBERS}/${aoife.id}/payment`, async ({ request }) => {
        posts.push((await request.json()) as RecordPaymentCommand)
        return HttpResponse.json({
          id: 'c10000000000000000000051',
          membershipId: createMembership().id,
          memberId: aoife.id,
          locationId: DUBLIN,
          processor: 'none',
          method: 'cash',
          amount: 7900,
          currency: 'EUR',
          status: 'succeeded',
          version: 0,
        })
      })
    )

    const { user } = renderAdminRoute(
      paths.adminMember.getHref(aoife.id),
      GYM_ON
    )
    const form = await screen.findByTestId(
      GymTestIds.PAYMENT_FORM,
      {},
      LAZY_PAGE
    )

    await user.type(
      within(form).getByLabelText(copy.member.payment.amount),
      '7900'
    )
    await user.type(
      within(form).getByLabelText(copy.member.payment.date),
      '2026-05-31'
    )
    await user.selectOptions(
      within(form).getByLabelText(copy.member.payment.method),
      'cash'
    )
    await user.click(screen.getByTestId(GymTestIds.PAYMENT_SUBMIT))

    await waitFor(() => {
      expect(posts).toEqual([
        {
          membershipId: createMembership().id,
          amount: 7900,
          paidOn: '2026-05-31',
          method: 'cash',
        },
      ])
    })
    expect(screen.getByTestId(GymTestIds.PAYMENT_RECORDED)).toHaveTextContent(
      copy.member.payment.recorded
    )
    expect(JSON.stringify(posts[0])).not.toContain('clientSecret')
  })
})
