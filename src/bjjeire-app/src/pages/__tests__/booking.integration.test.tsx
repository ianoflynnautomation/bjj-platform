import { http, HttpResponse } from 'msw'
import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { AccountTabsTestIds } from '@/constants/accountDataTestIds'
import { AdminTestIds } from '@/constants/adminDataTestIds'
import { BookingTestIds } from '@/constants/bookingDataTestIds'
import {
  ALL_OFF,
  LAZY_PAGE,
  renderAdminRoute,
} from '@/features/admin/testing/admin-test-helpers'
import {
  BOOKING_ADMIN_API,
  ME_BOOKING_API,
  TRIAL_API,
  seedBookingOn,
  seedMemberBookings,
} from '@/features/booking/testing/booking-test-helpers'
import type { FeatureFlagsMap } from '@/features/feature-flags'
import { server } from '@/testing/msw/server'
import { signInAsStaff } from '@/testing/staff-session'
import {
  SESSION_ID,
  createBookableSession,
  createBooking,
  createBookingRules,
  createPrivateSlot,
} from '@/testing/factories/booking.factory'
import type {
  BookCommand,
  SaveBookingRulesCommand,
  TrialCommand,
} from '@/types/booking'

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

const BOOKING_ON: FeatureFlagsMap = { ...ALL_OFF, Gym: true, Booking: true }
const copy = uiContent.booking

beforeEach(() => {
  accountMsal.getAllAccounts.mockReturnValue([{ username: 'aoife' }])
})

// ds-allow-hardcode:start: an issue number, not a colour
describe('Booking a class (#9240)', () => {
  // ds-allow-hardcode:end
  it('given a signed-in member, when they book a class, then the booking is sent and the cancellation rule is shown', async () => {
    seedBookingOn()
    seedMemberBookings()
    let sent: BookCommand | null = null
    server.use(
      http.post(ME_BOOKING_API, async ({ request }) => {
        sent = (await request.json()) as BookCommand
        return HttpResponse.json(createBooking(), { status: 201 })
      })
    )
    const user = userEvent.setup()
    renderAdminRoute(paths.memberBookings.path, BOOKING_ON)

    const row = await screen.findByTestId(
      BookingTestIds.SESSION_ROW,
      {},
      LAZY_PAGE
    )
    expect(row).toHaveTextContent('Fundamentals')
    expect(row).toHaveTextContent(createBookingRules().description)
    await user.click(within(row).getByTestId(BookingTestIds.BOOK))

    expect(await screen.findByRole('status')).toHaveTextContent(
      createBookingRules().description
    )
    expect(sent).toEqual({ sessionId: SESSION_ID, waitlist: false })
    const tab = screen.getByTestId(AccountTabsTestIds.BOOKINGS)
    expect(tab).toHaveAttribute('href', paths.memberBookings.getHref())
    expect(tab).toHaveTextContent(uiContent.account.tabs.bookings)
  })

  it('given the class filled up, when the API offers the waitlist, then the member joins it and sees their place', async () => {
    seedBookingOn()
    seedMemberBookings()
    const sent: BookCommand[] = []
    server.use(
      http.post(ME_BOOKING_API, async ({ request }) => {
        const body = (await request.json()) as BookCommand
        sent.push(body)
        return body.waitlist === true
          ? HttpResponse.json(
              createBooking({ state: 'waitlisted', waitlistPosition: 2 }),
              { status: 201 }
            )
          : HttpResponse.json(
              {
                type: 'urn:bjjeire:session-full',
                status: 409,
                waitlist: true,
              },
              { status: 409 }
            )
      })
    )
    const user = userEvent.setup()
    renderAdminRoute(paths.memberBookings.path, BOOKING_ON)

    await user.click(
      await screen.findByTestId(BookingTestIds.BOOK, {}, LAZY_PAGE)
    )
    expect(await screen.findByRole('alert')).toHaveTextContent('Fundamentals')
    await user.click(screen.getByTestId(BookingTestIds.JOIN_WAITLIST))

    expect(await screen.findByRole('status')).toHaveTextContent(
      copy.mine.waitlisted.replace('{position}', '2')
    )
    expect(sent.map(body => body.waitlist)).toEqual([false, true])
  })

  it('given a booking inside the window, when the member cancels it, then they are told the late rule applied', async () => {
    seedBookingOn()
    seedMemberBookings([createBooking()])
    server.use(
      http.delete(`${ME_BOOKING_API}/:id`, () =>
        HttpResponse.json(createBooking({ state: 'lateCancelled' }))
      )
    )
    const user = userEvent.setup()
    renderAdminRoute(paths.memberBookings.path, BOOKING_ON)

    const mine = await screen.findByTestId(
      BookingTestIds.MY_BOOKING,
      {},
      LAZY_PAGE
    )
    await user.click(within(mine).getByTestId(BookingTestIds.CANCEL))

    expect(await screen.findByRole('status')).toHaveTextContent(
      copy.mine.lateCancelled
    )
  })

  it('given Booking is off, when a member opens their bookings, then the page is not there', async () => {
    renderAdminRoute(paths.memberBookings.path, { ...ALL_OFF, Gym: true })

    await waitFor(() =>
      expect(screen.queryByTestId(BookingTestIds.MINE)).not.toBeInTheDocument()
    )
  })
})

// ds-allow-hardcode:start: an issue number, not a colour
describe('Trials on the class list (#9244)', () => {
  // ds-allow-hardcode:end
  it('given front desk, when they open bookings, then they see the class list with trials marked and can cancel for a member', async () => {
    signInAsStaff('FRONT_DESK')
    seedBookingOn()
    let cancelled = ''
    server.use(
      http.get(`${BOOKING_ADMIN_API}/session/:sessionId`, () =>
        HttpResponse.json([
          createBooking(),
          createBooking({
            id: 'c70000000000000000000002',
            memberId: null,
            memberName: 'Niamh Kelly',
            trial: true,
          }),
        ])
      ),
      http.post(`${BOOKING_ADMIN_API}/:id/cancel`, ({ params }) => {
        cancelled = String(params.id)
        return HttpResponse.json(createBooking({ state: 'cancelled' }))
      })
    )
    const user = userEvent.setup()
    renderAdminRoute(paths.adminBookings.path, BOOKING_ON)

    const list = await screen.findByTestId(
      BookingTestIds.CLASS_LIST,
      {},
      LAZY_PAGE
    )
    const rows = within(list).getAllByTestId(BookingTestIds.CLASS_LIST_ROW)
    expect(rows).toHaveLength(2)
    expect(rows[1]).toHaveTextContent(`Niamh Kelly · ${copy.admin.trial}`)
    expect(screen.getByTestId(AdminTestIds.TAB_BOOKINGS)).toBeInTheDocument()
    expect(
      screen.queryByTestId(BookingTestIds.RULES_SAVE)
    ).not.toBeInTheDocument()
    await user.click(within(rows[0]).getByTestId(BookingTestIds.ADMIN_CANCEL))

    await waitFor(() => expect(cancelled).toBe('c70000000000000000000001'))
  })
})

// ds-allow-hardcode:start: an issue number, not a colour
describe('Cancellation rules (#9242)', () => {
  // ds-allow-hardcode:end
  it('given a manager, when they set a late fee, then the rules are saved and the members’ wording is shown', async () => {
    signInAsStaff('MANAGER')
    seedBookingOn([])
    let saved: SaveBookingRulesCommand | null = null
    server.use(
      http.get(`${BOOKING_ADMIN_API}/rules/:locationId`, () =>
        HttpResponse.json(createBookingRules({ lateRule: 'none' }))
      ),
      http.put(
        `${BOOKING_ADMIN_API}/rules/:locationId`,
        async ({ request }) => {
          saved = (await request.json()) as SaveBookingRulesCommand
          return HttpResponse.json(
            createBookingRules({
              lateRule: 'fee',
              lateFee: 750,
              description:
                'Cancel at least 12 hours before class. A later cancellation or a no-show costs EUR 7.50.',
              version: 2,
            })
          )
        }
      ),
      http.get(`${BOOKING_ADMIN_API}/private-slot`, () => HttpResponse.json([]))
    )
    const user = userEvent.setup()
    renderAdminRoute(paths.adminBookings.path, BOOKING_ON)

    const rule = await screen.findByLabelText(
      copy.admin.lateRule,
      {},
      LAZY_PAGE
    )
    await user.selectOptions(rule, 'fee')
    const fee = screen.getByLabelText(copy.admin.lateFee)
    await user.clear(fee)
    await user.type(fee, '750')
    await user.click(screen.getByTestId(BookingTestIds.RULES_SAVE))

    expect(
      await screen.findByTestId(BookingTestIds.RULES_SAVED)
    ).toHaveTextContent('EUR 7.50')
    expect(saved).toEqual({
      cancelWindowHours: 12,
      lateRule: 'fee',
      lateFee: 750,
      waitlistCutOffHours: 2,
      trialLimit: 1,
      version: 1,
    })
  })
})

// ds-allow-hardcode:start: an issue number, not a colour
describe('Private lessons (#9243)', () => {
  // ds-allow-hardcode:end
  it('given an open time, when a member books it, then the booking is sent and they are told', async () => {
    seedBookingOn([])
    seedMemberBookings([], [createPrivateSlot()])
    let booked = ''
    server.use(
      http.post(`${ME_BOOKING_API}/private-slot/:slotId`, ({ params }) => {
        booked = String(params.slotId)
        return HttpResponse.json(
          createBooking({
            sessionId: null,
            privateSlotId: createPrivateSlot().id,
            payment: 'toPay',
          }),
          { status: 201 }
        )
      })
    )
    const user = userEvent.setup()
    renderAdminRoute(paths.memberBookings.path, BOOKING_ON)

    const slot = await screen.findByTestId(
      BookingTestIds.SLOT_ROW,
      {},
      LAZY_PAGE
    )
    expect(slot).toHaveTextContent('Ciarán Walsh')
    await user.click(within(slot).getByTestId(BookingTestIds.BOOK_SLOT))

    expect(await screen.findByRole('status')).toHaveTextContent(
      copy.mine.privateBooked
    )
    expect(booked).toBe(createPrivateSlot().id)
  })

  it('given a coach, when they open bookings, then they see only private-lesson times', async () => {
    signInAsStaff('COACH')
    seedBookingOn()
    server.use(
      http.get(`${BOOKING_ADMIN_API}/private-slot`, () =>
        HttpResponse.json([createPrivateSlot()])
      )
    )
    renderAdminRoute(paths.adminBookings.path, BOOKING_ON)

    expect(
      await screen.findByTestId(BookingTestIds.ADMIN_SLOT_ROW, {}, LAZY_PAGE)
    ).toHaveTextContent('Ciarán Walsh')
    expect(
      screen.queryByTestId(BookingTestIds.CLASS_LIST)
    ).not.toBeInTheDocument()
    expect(
      screen.queryByTestId(BookingTestIds.RULES_SAVE)
    ).not.toBeInTheDocument()
  })
})

// ds-allow-hardcode:start: an issue number, not a colour
describe('Trial classes (#9244)', () => {
  // ds-allow-hardcode:end
  it('given a visitor, when they choose a class and give their name and email, then the trial is booked with no sign-in', async () => {
    accountMsal.getAllAccounts.mockReturnValue([])
    seedBookingOn([
      createBookableSession(),
      createBookableSession({
        sessionId: 'c60000000000000000000002',
        className: 'Full class',
        placesLeft: 0,
      }),
    ])
    let sent: TrialCommand | null = null
    let authorization: string | null = 'unset'
    server.use(
      http.post(TRIAL_API, async ({ request }) => {
        authorization = request.headers.get('Authorization')
        sent = (await request.json()) as TrialCommand
        return HttpResponse.json(
          {
            bookingId: 'c70000000000000000000009',
            sessionId: SESSION_ID,
            className: 'Fundamentals',
            startsAt: '2026-06-02T18:00:00Z',
          },
          { status: 201 }
        )
      })
    )
    const user = userEvent.setup()
    renderAdminRoute(paths.trial.path, BOOKING_ON)

    await screen.findByTestId(BookingTestIds.TRIAL_FORM, {}, LAZY_PAGE)
    expect(screen.queryByText(/Full class/u)).not.toBeInTheDocument()
    await user.click(screen.getByRole('radio', { name: /Fundamentals/u }))
    await user.type(screen.getByLabelText(copy.trial.name), 'Niamh Kelly')
    await user.type(
      screen.getByLabelText(copy.trial.email),
      'niamh@example.test'
    )
    await user.click(screen.getByTestId(BookingTestIds.TRIAL_SUBMIT))

    expect(
      await screen.findByTestId(BookingTestIds.TRIAL_DONE)
    ).toHaveTextContent('Fundamentals')
    expect(sent).toEqual({
      sessionId: SESSION_ID,
      name: 'Niamh Kelly',
      email: 'niamh@example.test',
    })
    expect(authorization).toBeNull()
  })

  it('given a visitor who already had a trial, when the API refuses, then they are told to ask about joining', async () => {
    accountMsal.getAllAccounts.mockReturnValue([])
    seedBookingOn()
    server.use(
      http.post(TRIAL_API, () =>
        HttpResponse.json(
          { type: 'urn:bjjeire:trial-limit', status: 409 },
          { status: 409 }
        )
      )
    )
    const user = userEvent.setup()
    renderAdminRoute(paths.trial.path, BOOKING_ON)

    await user.click(
      await screen.findByRole('radio', { name: /Fundamentals/u }, LAZY_PAGE)
    )
    await user.type(screen.getByLabelText(copy.trial.name), 'Niamh Kelly')
    await user.type(
      screen.getByLabelText(copy.trial.email),
      'niamh@example.test'
    )
    await user.click(screen.getByTestId(BookingTestIds.TRIAL_SUBMIT))

    expect(await screen.findByRole('alert')).toHaveTextContent(
      copy.trial.errors['urn:bjjeire:trial-limit']
    )
  })
})
