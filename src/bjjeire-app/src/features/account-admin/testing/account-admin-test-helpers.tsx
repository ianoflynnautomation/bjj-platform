import { http, HttpResponse } from 'msw'
import { API_ROUTES } from '@/config/api-routes'
import { paths } from '@/config/paths'
import { server } from '@/testing/msw/server'
import { renderWithProviders } from '@/testing/render-utils'
import { testApiUrl } from '@/testing/seed-helpers'
import type { AdminAccountDto } from '@/types/account'
import AdminAccountsPage from '@/pages/AdminAccountsPage'

export const ACCOUNT_ADMIN_API = testApiUrl(API_ROUTES.accountAdmin)

export interface Captured<T> {
  calls: T[]
  authorization: (string | null)[]
}

/** Answers a lookup for exactly `account.email` with the account, and any other email with 404; records each email. */
export function seedAccountLookup(
  account: AdminAccountDto | null
): Captured<string | null> {
  const captured: Captured<string | null> = { calls: [], authorization: [] }
  server.use(
    http.get(ACCOUNT_ADMIN_API, ({ request }) => {
      const email = new URL(request.url).searchParams.get('email')
      captured.calls.push(email)
      captured.authorization.push(request.headers.get('Authorization'))
      if (account && email === account.email) {
        return HttpResponse.json(account)
      }
      return HttpResponse.json(
        { type: 'urn:bjjeire:not-found', status: 404 },
        { status: 404 }
      )
    })
  )
  return captured
}

/** Answers a deletion with 204, or with the given problem status; records each id. */
export function seedAccountDelete(
  status: 204 | 409 | 500 = 204
): Captured<string> {
  const captured: Captured<string> = { calls: [], authorization: [] }
  server.use(
    http.delete(`${ACCOUNT_ADMIN_API}/:id`, ({ params, request }) => {
      captured.calls.push(String(params.id))
      captured.authorization.push(request.headers.get('Authorization'))
      if (status === 204) {
        return new HttpResponse(null, { status: 204 })
      }
      return HttpResponse.json(
        {
          type:
            status === 409
              ? 'urn:bjjeire:account-deletion-blocked'
              : 'urn:bjjeire:internal-server-error',
          status,
        },
        { status }
      )
    })
  )
  return captured
}

/** Opens /admin/accounts with both parts it serves on, unless `flags` says otherwise. */
export function renderAdminAccountsPage(
  flags: Record<string, boolean> = { BjjEireCompetitions: true, Merch: true }
): ReturnType<typeof renderWithProviders> {
  return renderWithProviders(<AdminAccountsPage />, {
    initialRoutes: [paths.adminAccounts.path],
    featureFlags: flags,
  })
}
