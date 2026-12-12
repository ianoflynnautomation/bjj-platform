import { http, HttpResponse } from 'msw'
import { API_ROUTES } from '@/config/api-routes'

/** No staff sign-in to continue, unless a test signs one in (`signInAsStaff`). */
export const staffHandlers = [
  http.post(`*${API_ROUTES.staffSession}/refresh`, () =>
    HttpResponse.json(
      { type: 'urn:bjjeire:unauthorized', status: 401 },
      { status: 401 }
    )
  ),
  http.delete(`*${API_ROUTES.staffSession}`, () =>
    HttpResponse.json(null, { status: 204 })
  ),
]
