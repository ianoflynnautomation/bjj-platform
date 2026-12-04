import { http, HttpResponse } from 'msw'
import { API_ROUTES } from '@/config/api-routes'
import {
  createPaginatedCompetitions,
  createCompetition,
  createCompetitionSummary,
} from '../../factories/competition.factory'
import { createPaginatedAdminRegistrations } from '../../factories/registration.factory'
import { createEmptyLeaderboard } from '../../factories/result.factory'

export const competitionsHandlers = [
  // Academy suggestions (#9013): none unless a test seeds some. Before the slug route: `academies` is not a slug.
  http.get(`*${API_ROUTES.academySuggestions}`, () => HttpResponse.json([])),
  // Registered before the slug route: `admin` is not a slug.
  http.get(`*${API_ROUTES.competitionsAdmin}`, () =>
    HttpResponse.json(
      createPaginatedCompetitions(
        [createCompetitionSummary({ status: 'DRAFT' })],
        1,
        1
      )
    )
  ),
  // The results tab: no divisions with competitors unless a test seeds them.
  http.get(`*${API_ROUTES.competitionsAdmin}/:id/result`, () =>
    HttpResponse.json([])
  ),
  http.get(`*${API_ROUTES.competitionsAdmin}/:id`, ({ params }) =>
    HttpResponse.json(
      createCompetition({ id: String(params.id), status: 'DRAFT' })
    )
  ),
  // No results yet (#5034), unless a test seeds them.
  http.get(`*${API_ROUTES.competitions}/:id/leaderboard`, () =>
    HttpResponse.json(createEmptyLeaderboard())
  ),
  // The organiser's sign-up list: empty unless a test seeds one.
  http.get(`*${API_ROUTES.competitions}/:id/registration`, () =>
    HttpResponse.json(createPaginatedAdminRegistrations([]))
  ),
  http.get(`*${API_ROUTES.competitions}`, () =>
    HttpResponse.json(
      createPaginatedCompetitions([createCompetitionSummary()], 1, 1)
    )
  ),
  http.get(`*${API_ROUTES.competitions}/:slug`, ({ params }) =>
    HttpResponse.json(createCompetition({ slug: String(params.slug) }))
  ),
]
