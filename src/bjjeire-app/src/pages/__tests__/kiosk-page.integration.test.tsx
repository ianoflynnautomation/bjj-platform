import 'fake-indexeddb/auto'
import { http, HttpResponse } from 'msw'
import { screen, waitFor } from '@testing-library/react'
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
