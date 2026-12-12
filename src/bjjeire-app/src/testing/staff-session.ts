import { http, HttpResponse } from 'msw'
import { API_ROUTES } from '@/config/api-routes'
import type { StaffMeDto, StaffRole, StaffSessionDto } from '@/types/staff'
import { createStaffSession } from './factories/staff.factory'
import { server } from './msw/server'
import { testApiUrl } from './seed-helpers'

export const STAFF_REFRESH_URL = testApiUrl(
  `${API_ROUTES.staffSession}/refresh`
)

const UNAUTHORIZED = { type: 'urn:bjjeire:unauthorized', status: 401 }

/**
 * The browser holds a staff sign-in (spec 007 slice 5): the refresh cookie
 * answers with this session, so the admin gate opens and every admin request
 * carries `STAFF_TOKEN`. Signing out ends it on the server, as the API does:
 * a later refresh, in any tab, is 401.
 */
export function signInAsStaff(
  role: StaffRole = 'OWNER',
  overrides: Partial<StaffMeDto> = {}
): StaffSessionDto {
  const session = createStaffSession(role, overrides)
  let ended = false
  server.use(
    http.post(STAFF_REFRESH_URL, () =>
      ended
        ? HttpResponse.json(UNAUTHORIZED, { status: 401 })
        : HttpResponse.json(session)
    ),
    http.delete(testApiUrl(API_ROUTES.staffSession), () => {
      ended = true
      return new HttpResponse(null, { status: 204 })
    })
  )
  return session
}

/** The browser holds no staff sign-in: the refresh cookie is missing or ended. */
export function signOutOfStaff(): void {
  server.use(
    http.post(STAFF_REFRESH_URL, () =>
      HttpResponse.json(UNAUTHORIZED, { status: 401 })
    )
  )
}

/** A passkey sign-in the API accepts: options, then the verified session. Returns the answers it was sent. */
export function seedPasskeySignIn(
  role: StaffRole = 'OWNER',
  overrides: Partial<StaffMeDto> = {}
): { answers: unknown[] } {
  const answers: unknown[] = []
  const session = createStaffSession(role, overrides)
  server.use(
    http.post(testApiUrl(`${API_ROUTES.staffSession}/passkey/options`), () =>
      HttpResponse.json({
        ceremonyId: 'ceremony-1',
        publicKey: { challenge: 'Y2hhbGxlbmdl', rpId: 'localhost' },
      })
    ),
    http.post(
      testApiUrl(`${API_ROUTES.staffSession}/passkey`),
      async ({ request }) => {
        answers.push(await request.json())
        return HttpResponse.json(session)
      }
    )
  )
  return { answers }
}
