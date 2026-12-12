import { http, HttpResponse } from 'msw'
import { API_ROUTES } from '@/config/api-routes'
import { createPaginatedProducts } from '@/testing/factories/product.factory'
import { server } from '@/testing/msw/server'
import { testApiUrl } from '@/testing/seed-helpers'
import type {
  StaffLoginDto,
  SupportActionDto,
  SupportGrantDto,
} from '@/types/staff'

export const STAFF_LOGINS_API = testApiUrl(API_ROUTES.staffAdminLogins)
export const SUPPORT_GRANTS_API = testApiUrl(API_ROUTES.staffAdminSupportGrants)

export interface Sent {
  bodies: unknown[]
  authorization: (string | null)[]
}

function sent(): Sent {
  return { bodies: [], authorization: [] }
}

/** Answers the staff list, and records each request. */
export function seedStaffLogins(logins: StaffLoginDto[]): Sent {
  const captured = sent()
  server.use(
    http.get(STAFF_LOGINS_API, ({ request }) => {
      captured.authorization.push(request.headers.get('Authorization'))
      return HttpResponse.json(createPaginatedProducts(logins, 1, 1))
    })
  )
  return captured
}

/** Answers an invitation with `created`, or the problem given. */
export function seedInvite(
  answer: StaffLoginDto | { status: number; detail: string }
): Sent {
  const captured = sent()
  server.use(
    http.post(STAFF_LOGINS_API, async ({ request }) => {
      captured.bodies.push(await request.json())
      captured.authorization.push(request.headers.get('Authorization'))
      return 'status' in answer
        ? HttpResponse.json(
            { type: 'urn:bjjeire:conflict', ...answer },
            { status: answer.status }
          )
        : HttpResponse.json(answer, { status: 201 })
    })
  )
  return captured
}

/** Answers a change to one login with `changed`, or the problem given (such as the last owner, #9104). */
export function seedUpdateStaff(
  id: string,
  answer: StaffLoginDto | { status: number; type: string; detail: string }
): Sent {
  const captured = sent()
  server.use(
    http.put(`${STAFF_LOGINS_API}/${id}`, async ({ request }) => {
      captured.bodies.push(await request.json())
      return 'status' in answer
        ? HttpResponse.json(answer, { status: answer.status })
        : HttpResponse.json(answer)
    })
  )
  return captured
}

export function seedRemoveStaff(id: string): Sent {
  const captured = sent()
  server.use(
    http.delete(`${STAFF_LOGINS_API}/${id}`, ({ request }) => {
      captured.authorization.push(request.headers.get('Authorization'))
      return new HttpResponse(null, { status: 204 })
    })
  )
  return captured
}

export function seedSupportGrants(grants: SupportGrantDto[]): Sent {
  const captured = sent()
  server.use(
    http.get(SUPPORT_GRANTS_API, ({ request }) => {
      captured.authorization.push(request.headers.get('Authorization'))
      return HttpResponse.json(createPaginatedProducts(grants, 1, 1))
    })
  )
  return captured
}

export function seedCreateSupportGrant(created: SupportGrantDto): Sent {
  const captured = sent()
  server.use(
    http.post(SUPPORT_GRANTS_API, async ({ request }) => {
      captured.bodies.push(await request.json())
      return HttpResponse.json(created, { status: 201 })
    })
  )
  return captured
}

export function seedEndSupportGrant(ended: SupportGrantDto): Sent {
  const captured = sent()
  server.use(
    http.post(`${SUPPORT_GRANTS_API}/${ended.id}/end`, () => {
      captured.bodies.push(null)
      return HttpResponse.json(ended)
    })
  )
  return captured
}

export function seedSupportActions(
  grantId: string,
  actions: SupportActionDto[]
): void {
  server.use(
    http.get(`${SUPPORT_GRANTS_API}/${grantId}/action`, () =>
      HttpResponse.json(createPaginatedProducts(actions, 1, 1))
    )
  )
}
