import { http, HttpResponse } from 'msw'
import { API_ROUTES } from '@/config/api-routes'
import { paths } from '@/config/paths'
import { server } from '@/testing/msw/server'
import { renderWithProviders } from '@/testing/render-utils'
import { testApiUrl } from '@/testing/seed-helpers'
import { createUnsavedAccount } from '@/testing/factories/account.factory'
import type { FeatureFlagName } from '@/features/feature-flags/types'
import type {
  AccountDto,
  CompetitorHistoryDto,
  SaveAccountCommand,
} from '@/types/account'
import ProfilePage from '@/pages/ProfilePage'

export const ACCOUNT_ME_API = testApiUrl(`${API_ROUTES.account}/me`)
export const ACADEMY_SUGGESTIONS_API = testApiUrl(API_ROUTES.academySuggestions)

export interface Captured<T> {
  calls: T[]
  authorization: (string | null)[]
}

export function seedOwnProfile(profile: AccountDto | null): Captured<null> {
  const captured: Captured<null> = { calls: [], authorization: [] }
  server.use(
    http.get(ACCOUNT_ME_API, ({ request }) => {
      captured.calls.push(null)
      captured.authorization.push(request.headers.get('Authorization'))
      return HttpResponse.json(
        profile ?? createUnsavedAccount('new@example.test')
      )
    })
  )
  return captured
}

export function seedOwnHistory(history: CompetitorHistoryDto): void {
  server.use(
    http.get(`${ACCOUNT_ME_API}/competitions`, () => HttpResponse.json(history))
  )
}

export function seedSaveProfile(
  respond: (command: SaveAccountCommand) => AccountDto
): Captured<SaveAccountCommand> {
  const captured: Captured<SaveAccountCommand> = {
    calls: [],
    authorization: [],
  }
  server.use(
    http.put(ACCOUNT_ME_API, async ({ request }) => {
      const command = (await request.json()) as SaveAccountCommand
      captured.calls.push(command)
      captured.authorization.push(request.headers.get('Authorization'))
      return HttpResponse.json(respond(command))
    })
  )
  return captured
}

export function seedDeleteAccount(status: 204 | 409 = 204): Captured<null> {
  const captured: Captured<null> = { calls: [], authorization: [] }
  server.use(
    http.delete(ACCOUNT_ME_API, ({ request }) => {
      captured.calls.push(null)
      captured.authorization.push(request.headers.get('Authorization'))
      return status === 204
        ? new HttpResponse(null, { status: 204 })
        : HttpResponse.json(
            {
              type: 'urn:bjjeire:account-deletion-blocked',
              status: 409,
              detail:
                'You have a sign-up that is awaiting payment or confirmed. Cancel it before deleting your account.',
            },
            { status: 409 }
          )
    })
  )
  return captured
}

/** The data export (#7028): the file's JSON text, or the 429 sent past the hourly limit. */
export function seedAccountDataExport(body: string | 429): Captured<null> {
  const captured: Captured<null> = { calls: [], authorization: [] }
  server.use(
    http.get(`${ACCOUNT_ME_API}/export`, ({ request }) => {
      captured.calls.push(null)
      captured.authorization.push(request.headers.get('Authorization'))
      return body === 429
        ? HttpResponse.json(
            {
              type: 'urn:bjjeire:rate-limit-exceeded',
              status: 429,
              detail:
                'You have downloaded your data 5 times in the last hour. Try again later.',
            },
            { status: 429, headers: { 'Retry-After': '1200' } }
          )
        : new HttpResponse(body, {
            headers: {
              'Content-Type': 'application/json',
              'Content-Disposition':
                'attachment; filename="bjjeire-account-data.json"',
            },
          })
    })
  )
  return captured
}

/** Academy names the suggestions route offers (#9013); records each query it was asked. */
export function seedAcademySuggestions(names: string[]): { queries: string[] } {
  const captured = { queries: [] as string[] }
  server.use(
    http.get(ACADEMY_SUGGESTIONS_API, ({ request }) => {
      captured.queries.push(new URL(request.url).searchParams.get('q') ?? '')
      return HttpResponse.json(names.map(name => ({ name })))
    })
  )
  return captured
}

export function renderProfilePage(
  featureFlags: Partial<Record<FeatureFlagName, boolean>> = {
    BjjEireCompetitions: true,
  }
): ReturnType<typeof renderWithProviders> {
  return renderWithProviders(<ProfilePage />, {
    initialRoutes: [paths.accountProfile.path],
    featureFlags,
  })
}
