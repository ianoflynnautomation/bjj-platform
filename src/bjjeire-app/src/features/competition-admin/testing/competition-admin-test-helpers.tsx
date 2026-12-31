import { http, HttpResponse } from 'msw'
import { Route, Routes } from 'react-router'
import { API_ROUTES } from '@/config/api-routes'
import { paths } from '@/config/paths'
import { server } from '@/testing/msw/server'
import { renderWithProviders } from '@/testing/render-utils'
import { testApiUrl } from '@/testing/seed-helpers'
import { createPaginatedCompetitions } from '@/testing/factories/competition.factory'
import { createPaginatedAdminRegistrations } from '@/testing/factories/registration.factory'
import type {
  AdminCancelCommand,
  AdminRegistrationDto,
  CancellationDto,
  ChangeDivisionCommand,
  MergeTeamsCommand,
  TeamMergeDto,
} from '@/types/registrations'
import type {
  AdminDivisionResultDto,
  CompetitionCommand,
  CompetitionDto,
  CompetitionSummaryDto,
  RecordResultCommand,
  UpdateCompetitionCommand,
} from '@/types/competitions'
import AdminCompetitionsPage from '@/pages/AdminCompetitionsPage'
import AdminCompetitionPage from '@/pages/AdminCompetitionPage'

export const COMPETITIONS_API = testApiUrl(API_ROUTES.competitions)
export const COMPETITIONS_ADMIN_API = testApiUrl(API_ROUTES.competitionsAdmin)
export const ADMIN_EDIT_PROBE = 'admin-edit-probe'

export interface Captured<T> {
  calls: T[]
  authorization: (string | null)[]
}

function capture<T>(): Captured<T> {
  return { calls: [], authorization: [] }
}

export function seedAdminCompetitions(
  competitions: CompetitionSummaryDto[]
): Captured<null> {
  const captured = capture<null>()
  server.use(
    http.get(COMPETITIONS_ADMIN_API, ({ request }) => {
      captured.calls.push(null)
      captured.authorization.push(request.headers.get('Authorization'))
      return HttpResponse.json(createPaginatedCompetitions(competitions, 1, 1))
    })
  )
  return captured
}

export function seedAdminCompetition(competition: CompetitionDto): void {
  server.use(
    http.get(`${COMPETITIONS_ADMIN_API}/${competition.id}`, () =>
      HttpResponse.json(competition)
    )
  )
}

export function seedAdminCompetitionMissing(id: string): void {
  server.use(
    http.get(`${COMPETITIONS_ADMIN_API}/${id}`, () =>
      HttpResponse.json({ type: 'urn:bjjeire:not-found' }, { status: 404 })
    )
  )
}

/** The API's refusal of a competition at a location the staff member does not work at (#9102). */
export function seedAdminCompetitionElsewhere(id: string): void {
  server.use(
    http.get(`${COMPETITIONS_ADMIN_API}/${id}`, () =>
      HttpResponse.json(
        { type: 'urn:bjjeire:forbidden', status: 403, reason: 'location' },
        { status: 403 }
      )
    )
  )
}

export function seedCreate(
  respond: (command: CompetitionCommand) => CompetitionDto
): Captured<CompetitionCommand> {
  const captured = capture<CompetitionCommand>()
  server.use(
    http.post(COMPETITIONS_API, async ({ request }) => {
      const command = (await request.json()) as CompetitionCommand
      captured.calls.push(command)
      captured.authorization.push(request.headers.get('Authorization'))
      return HttpResponse.json(respond(command), { status: 201 })
    })
  )
  return captured
}

export function seedUpdate(
  id: string,
  respond: (command: UpdateCompetitionCommand) => CompetitionDto
): Captured<UpdateCompetitionCommand> {
  const captured = capture<UpdateCompetitionCommand>()
  server.use(
    http.put(`${COMPETITIONS_API}/${id}`, async ({ request }) => {
      const command = (await request.json()) as UpdateCompetitionCommand
      captured.calls.push(command)
      captured.authorization.push(request.headers.get('Authorization'))
      return HttpResponse.json(respond(command))
    })
  )
  return captured
}

export function seedUpdateProblem(
  id: string,
  status: number,
  problem: { type: string; detail: string }
): void {
  server.use(
    http.put(`${COMPETITIONS_API}/${id}`, () =>
      HttpResponse.json({ ...problem, status }, { status })
    )
  )
}

export function seedPublish(
  id: string,
  published: CompetitionDto
): Captured<null> {
  const captured = capture<null>()
  server.use(
    http.post(`${COMPETITIONS_API}/${id}/publish`, ({ request }) => {
      captured.calls.push(null)
      captured.authorization.push(request.headers.get('Authorization'))
      return HttpResponse.json(published)
    })
  )
  return captured
}

export function seedCancelCompetition(
  id: string,
  cancelled: CompetitionDto
): Captured<null> {
  const captured = capture<null>()
  server.use(
    http.post(`${COMPETITIONS_API}/${id}/cancel`, ({ request }) => {
      captured.calls.push(null)
      captured.authorization.push(request.headers.get('Authorization'))
      return HttpResponse.json(cancelled)
    })
  )
  return captured
}

/** Answers each read with the next list, then keeps repeating the last. */
export function seedAdminRegistrations(
  id: string,
  ...lists: AdminRegistrationDto[][]
): Captured<null> {
  const captured = capture<null>()
  server.use(
    http.get(`${COMPETITIONS_API}/${id}/registration`, ({ request }) => {
      const index = Math.min(captured.calls.length, lists.length - 1)
      captured.calls.push(null)
      captured.authorization.push(request.headers.get('Authorization'))
      if (new URL(request.url).searchParams.get('format') === 'csv') {
        return new HttpResponse('registrationId,displayName\r\n', {
          headers: { 'Content-Type': 'text/csv' },
        })
      }
      return HttpResponse.json(
        createPaginatedAdminRegistrations(lists[index] ?? [])
      )
    })
  )
  return captured
}

export function seedAdminMove(
  id: string,
  registrationId: string,
  moved: AdminRegistrationDto
): Captured<ChangeDivisionCommand> {
  const captured = capture<ChangeDivisionCommand>()
  server.use(
    http.put(
      `${COMPETITIONS_API}/${id}/registration/${registrationId}/division`,
      async ({ request }) => {
        captured.calls.push((await request.json()) as ChangeDivisionCommand)
        captured.authorization.push(request.headers.get('Authorization'))
        return HttpResponse.json(moved)
      }
    )
  )
  return captured
}

export function seedAdminCancel(
  id: string,
  registrationId: string,
  outcome: CancellationDto
): Captured<AdminCancelCommand> {
  const captured = capture<AdminCancelCommand>()
  server.use(
    http.post(
      `${COMPETITIONS_API}/${id}/registration/${registrationId}/cancel`,
      async ({ request }) => {
        captured.calls.push((await request.json()) as AdminCancelCommand)
        captured.authorization.push(request.headers.get('Authorization'))
        return HttpResponse.json(outcome)
      }
    )
  )
  return captured
}

export function seedMerge(
  id: string,
  result: TeamMergeDto
): Captured<MergeTeamsCommand> {
  const captured = capture<MergeTeamsCommand>()
  server.use(
    http.post(`${COMPETITIONS_API}/${id}/team-merge`, async ({ request }) => {
      captured.calls.push((await request.json()) as MergeTeamsCommand)
      captured.authorization.push(request.headers.get('Authorization'))
      return HttpResponse.json(result)
    })
  )
  return captured
}

const FLAGS = { Competitions: true }

export function renderAdminCompetitionsPage(): ReturnType<
  typeof renderWithProviders
> {
  return renderWithProviders(
    <Routes>
      <Route
        path={paths.adminCompetitions.path}
        element={<AdminCompetitionsPage />}
      />
      <Route
        path={paths.adminCompetition.path}
        element={<p data-testid={ADMIN_EDIT_PROBE} />}
      />
    </Routes>,
    {
      initialRoutes: [paths.adminCompetitions.path],
      featureFlags: FLAGS,
    }
  )
}

export function renderAdminCompetitionPage(
  id: string
): ReturnType<typeof renderWithProviders> {
  return renderWithProviders(
    <Routes>
      <Route
        path={paths.adminCompetition.path}
        element={<AdminCompetitionPage />}
      />
    </Routes>,
    {
      initialRoutes: [paths.adminCompetition.getHref(id)],
      featureFlags: FLAGS,
    }
  )
}

/** Answers each read of the results tab with the next list, then keeps repeating the last. */
export function seedAdminResults(
  id: string,
  ...lists: AdminDivisionResultDto[][]
): Captured<null> {
  const captured = capture<null>()
  server.use(
    http.get(`${COMPETITIONS_ADMIN_API}/${id}/result`, ({ request }) => {
      captured.calls.push(null)
      captured.authorization.push(request.headers.get('Authorization'))
      const list = lists[Math.min(captured.calls.length - 1, lists.length - 1)]
      return HttpResponse.json(list)
    })
  )
  return captured
}

export interface RecordedResult {
  divisionId: string
  command: RecordResultCommand
}

export function seedRecordResult(
  id: string,
  respond: (
    divisionId: string,
    command: RecordResultCommand
  ) => AdminDivisionResultDto | Response
): Captured<RecordedResult> {
  const captured = capture<RecordedResult>()
  server.use(
    http.put(
      `${COMPETITIONS_API}/${id}/division/:divisionId/result`,
      async ({ request, params }) => {
        const command = (await request.json()) as RecordResultCommand
        const divisionId = String(params.divisionId)
        captured.calls.push({ divisionId, command })
        captured.authorization.push(request.headers.get('Authorization'))
        const answer = respond(divisionId, command)
        return answer instanceof Response ? answer : HttpResponse.json(answer)
      }
    )
  )
  return captured
}

export function seedClearResult(id: string): Captured<string> {
  const captured = capture<string>()
  server.use(
    http.delete(
      `${COMPETITIONS_API}/${id}/division/:divisionId/result`,
      ({ request, params }) => {
        captured.calls.push(String(params.divisionId))
        captured.authorization.push(request.headers.get('Authorization'))
        return new HttpResponse(null, { status: 204 })
      }
    )
  )
  return captured
}

export function seedFinish(
  id: string,
  finished: CompetitionDto
): Captured<null> {
  const captured = capture<null>()
  server.use(
    http.post(`${COMPETITIONS_API}/${id}/finish`, ({ request }) => {
      captured.calls.push(null)
      captured.authorization.push(request.headers.get('Authorization'))
      return HttpResponse.json(finished)
    })
  )
  return captured
}
