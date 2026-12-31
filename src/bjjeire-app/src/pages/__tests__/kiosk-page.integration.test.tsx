import 'fake-indexeddb/auto'
import { http, HttpResponse } from 'msw'
import { screen, waitFor, within } from '@testing-library/react'
import { beforeEach, describe, expect, it } from 'vitest'
import { API_ROUTES } from '@/config/api-routes'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { KioskTestIds } from '@/constants/kioskDataTestIds'
import {
  ALL_OFF,
  LAZY_PAGE,
  renderAdminRoute,
} from '@/features/admin/testing/admin-test-helpers'
import { resetKioskDevice, saveDeviceToken } from '@/lib/kiosk-device'
import { server } from '@/testing/msw/server'
import { signInAsStaff } from '@/testing/staff-session'
import { testApiUrl } from '@/testing/seed-helpers'
import { createGymPage } from '@/testing/factories/gym.factory'
import {
  CLASS_AT,
  createAttendance,
  createRefusal,
} from '@/testing/factories/attendance.factory'
import { formatDublinDateTime } from '@/utils/dublin-time'
import type { FeatureFlagsMap } from '@/features/feature-flags'
import type { KioskTodayDto } from '@/types/kiosk'
import type { UserEvent } from '@testing-library/user-event'

const ATTENDANCE_ON: FeatureFlagsMap = { ...ALL_OFF, Attendance: true }
const ACCESS_ON: FeatureFlagsMap = {
  ...ATTENDANCE_ON,
  FacilityAccess: true,
}
const copy = uiContent.kiosk
const HERE = 'bbbbbbbbbbbbbbbbbbbbbbbb'
const ALLOWED = 'aoife-code'
const FROZEN = 'frozen-code'

describe('check-in tablet', () => {
  beforeEach(async () => {
    await resetKioskDevice()
    setLine(true)
  })

  // #9223. The tablet keeps allowed check-ins while offline and records them once.
  it('keeps three check-ins while offline and records them once on reconnect', async () => {
    const synced: { checkIns: { code: string }[] }[] = []
    server.use(
      http.get(testApiUrl(`${API_ROUTES.attendanceKiosk}/today`), () =>
        HttpResponse.json(today())
      ),
      http.post(
        testApiUrl(`${API_ROUTES.attendanceKiosk}/sync`),
        async ({ request }) => {
          synced.push(
            (await request.json()) as { checkIns: { code: string }[] }
          )
          return HttpResponse.json({ results: [] })
        }
      )
    )
    await saveDeviceToken('tablet-token')
    const { user } = renderAdminRoute(paths.kiosk.path, ATTENDANCE_ON)
    await screen.findByTestId(KioskTestIds.READY, {}, LAZY_PAGE)

    setLine(false)
    expect(await screen.findByTestId(KioskTestIds.OFFLINE)).toBeInTheDocument()

    await user.type(screen.getByLabelText(copy.code), ALLOWED)
    await checkIn(user)
    await checkIn(user)
    await checkIn(user)

    await user.clear(screen.getByLabelText(copy.code))
    await user.type(screen.getByLabelText(copy.code), FROZEN)
    await user.click(screen.getByTestId(KioskTestIds.SUBMIT))
    expect(await screen.findByTestId(KioskTestIds.REFUSAL)).toHaveTextContent(
      copy.reasons.frozen
    )

    setLine(true)
    await waitFor(() => expect(synced).toHaveLength(1))
    expect(synced[0]?.checkIns).toHaveLength(3)
    expect(synced[0]?.checkIns.every(item => item.code === ALLOWED)).toBe(true)
    expect(screen.queryByTestId(KioskTestIds.OFFLINE)).not.toBeInTheDocument()
  })

  it('lists attendance for staff while Attendance is on', async () => {
    signInAsStaff('FRONT_DESK')
    server.use(
      http.get(testApiUrl(API_ROUTES.attendanceAdmin), () =>
        HttpResponse.json(
          createGymPage([
            {
              id: 'c10000000000000000000041',
              memberId: 'c10000000000000000000001',
              memberName: 'Aoife Byrne',
              locationId: HERE,
              at: '2026-05-31T00:00:00Z',
              sessionDate: '2026-05-31',
              method: 'code',
              opId: 'op-1',
            },
          ])
        )
      )
    )
    renderAdminRoute(paths.adminAttendance.path, ATTENDANCE_ON)
    expect(
      await screen.findByText('Aoife Byrne', {}, LAZY_PAGE)
    ).toBeInTheDocument()
  })

  // #9220. Each member is listed under the class they attended.
  it('lists who attended under each class', async () => {
    signInAsStaff('COACH')
    server.use(
      http.get(testApiUrl(API_ROUTES.attendanceAdmin), () =>
        HttpResponse.json(
          createGymPage([
            createAttendance({ id: 'a1', memberName: 'Aoife Byrne' }),
            createAttendance({
              id: 'a2',
              memberName: 'Sean Walsh',
              sessionId: null,
              className: null,
              startsAt: null,
            }),
          ])
        )
      )
    )
    renderAdminRoute(paths.adminAttendance.path, ATTENDANCE_ON)

    const fundamentals = await screen.findByRole(
      'list',
      { name: `Fundamentals, ${formatDublinDateTime(CLASS_AT)}` },
      LAZY_PAGE
    )
    expect(within(fundamentals).getAllByRole('listitem')).toHaveLength(1)
    expect(within(fundamentals).getByText('Aoife Byrne')).toBeInTheDocument()
    expect(
      within(
        screen.getByRole('list', { name: copy.attendance.noClass })
      ).getByText('Sean Walsh')
    ).toBeInTheDocument()
    expect(screen.queryByTestId(KioskTestIds.REFUSALS)).not.toBeInTheDocument()
  })

  // #9221. The front desk lets a refused member in, and a reason is required.
  it('lets the front desk override a refusal with a reason', async () => {
    signInAsStaff('FRONT_DESK')
    const sent: unknown[] = []
    server.use(
      http.get(testApiUrl(API_ROUTES.attendanceAdmin), () =>
        HttpResponse.json(
          createGymPage(
            sent.length === 0
              ? []
              : [
                  createAttendance({
                    method: 'frontDesk',
                    overrideReason: 'Paid at the desk',
                  }),
                ]
          )
        )
      ),
      http.get(testApiUrl(`${API_ROUTES.attendanceAdmin}/refusal`), () =>
        HttpResponse.json(sent.length === 0 ? [createRefusal()] : [])
      ),
      http.post(
        testApiUrl(
          `${API_ROUTES.attendanceAdmin}/${createRefusal().id}/override`
        ),
        async ({ request }) => {
          sent.push(await request.json())
          return HttpResponse.json({ outcome: 'overridden', opId: 'op' })
        }
      )
    )
    const { user } = renderAdminRoute(paths.adminAttendance.path, ACCESS_ON)
    const refusals = copy.attendance.refusals

    expect(
      await screen.findByTestId(KioskTestIds.REFUSAL_ROW, {}, LAZY_PAGE)
    ).toHaveTextContent(copy.reasons.notCovered)
    await user.click(
      screen.getByRole('button', { name: refusals.openLabel('Aoife Byrne') })
    )
    await user.click(screen.getByTestId(KioskTestIds.OVERRIDE_SUBMIT))
    expect(screen.getByRole('alert')).toHaveTextContent(refusals.reasonRequired)
    expect(sent).toHaveLength(0)

    await user.type(screen.getByLabelText(refusals.reason), 'Paid at the desk')
    await user.click(screen.getByTestId(KioskTestIds.OVERRIDE_SUBMIT))

    expect(
      await screen.findByText(refusals.done('Aoife Byrne'))
    ).toBeInTheDocument()
    expect(sent).toEqual([{ reason: 'Paid at the desk' }])
    expect(
      await screen.findByTestId(KioskTestIds.ATTENDANCE_ROW)
    ).toHaveTextContent('Paid at the desk')
    await waitFor(() =>
      expect(
        screen.queryByTestId(KioskTestIds.REFUSAL_ROW)
      ).not.toBeInTheDocument()
    )
  })

  it('lists the access log for an owner while Facility Access is on', async () => {
    signInAsStaff('OWNER')
    server.use(
      http.get(testApiUrl(`${API_ROUTES.accessAdmin}/log`), () =>
        HttpResponse.json(
          createGymPage([
            {
              id: 'c10000000000000000000051',
              memberName: 'Aoife Byrne',
              locationId: HERE,
              at: '2026-05-31T00:00:00Z',
              outcome: 'refused',
              reason: 'outsideHours',
              opId: 'op-hours',
            },
          ])
        )
      )
    )
    renderAdminRoute(paths.adminAccessLog.path, ACCESS_ON)
    expect(
      await screen.findByText(/Outside the hours/u, {}, LAZY_PAGE)
    ).toBeInTheDocument()
  })
})

async function checkIn(user: UserEvent): Promise<void> {
  await user.click(screen.getByTestId(KioskTestIds.SUBMIT))
  await screen.findByText(copy.queued)
  await waitFor(() =>
    expect(screen.getByTestId(KioskTestIds.SUBMIT)).toHaveTextContent(
      copy.submit
    )
  )
}

function today(): KioskTodayDto {
  return {
    locationId: HERE,
    timeZone: 'Europe/Dublin',
    pastDueRefuses: true,
    pastDueRefuseAfterDays: 7,
    sessions: [],
    codes: [
      membership(ALLOWED, 'c10000000000000000000001', 'active'),
      membership(FROZEN, 'c10000000000000000000002', 'frozen'),
    ],
  }
}

function membership(
  code: string,
  memberId: string,
  state: string
): KioskTodayDto['codes'][number] {
  return {
    memberId,
    code,
    memberships: [
      {
        state,
        planId: 'c10000000000000000000011',
        kind: 'recurring',
        locationIds: [HERE],
        anyOpenHours: true,
        accessWindows: [],
      },
    ],
  }
}

function setLine(online: boolean): void {
  Object.defineProperty(navigator, 'onLine', {
    configurable: true,
    get: () => online,
  })
  window.dispatchEvent(new Event(online ? 'online' : 'offline'))
}
