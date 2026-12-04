import { http, HttpResponse } from 'msw'
import { Route, Routes } from 'react-router'
import { API_ROUTES } from '@/config/api-routes'
import { paths } from '@/config/paths'
import { server } from '@/testing/msw/server'
import { renderWithProviders } from '@/testing/render-utils'
import { createListSeeds, testApiUrl } from '@/testing/seed-helpers'
import {
  createPaginatedCompetitions,
  createCompetitionSummary,
} from '@/testing/factories/competition.factory'
import type {
  CompetitionDto,
  CompetitionSummaryDto,
  LeaderboardDto,
} from '@/types/competitions'
import CompetitionPage from '@/pages/CompetitionPage'
import CompetitionsPage from '@/pages/CompetitionsPage'

export const COMPETITIONS_API = testApiUrl(API_ROUTES.competitions)

const seeds = createListSeeds<CompetitionSummaryDto>(
  COMPETITIONS_API,
  createPaginatedCompetitions,
  () => [createCompetitionSummary()]
)

export const seedCompetitions = seeds.seed
export const seedCompetitionsError = seeds.seedError
export const seedCompetitionsPending = seeds.seedPending

export function seedCompetition(competition: CompetitionDto): void {
  server.use(
    http.get(`${COMPETITIONS_API}/${competition.slug}`, () =>
      HttpResponse.json(competition)
    )
  )
}

export function seedCompetitionStatus(slug: string, status: number): void {
  server.use(
    http.get(`${COMPETITIONS_API}/${slug}`, () =>
      HttpResponse.json(
        { type: 'urn:bjjeire:not-found', title: 'Resource Not Found', status },
        { status }
      )
    )
  )
}

const FLAGS = { Competitions: true }

export function renderCompetitionPage(
  slug: string
): ReturnType<typeof renderWithProviders> {
  return renderWithProviders(
    <Routes>
      <Route path={paths.competition.path} element={<CompetitionPage />} />
    </Routes>,
    {
      initialRoutes: [paths.competition.getHref(slug)],
      featureFlags: FLAGS,
    }
  )
}

export function seedCompetitionLeaderboard(
  id: string,
  leaderboard: LeaderboardDto
): void {
  server.use(
    http.get(`${COMPETITIONS_API}/${id}/leaderboard`, () =>
      HttpResponse.json(leaderboard)
    )
  )
}

/** Competitions: BJJ Éire's own competitions only (#9006). */
export function renderCompetitionsPage(
  featureFlags: Partial<Record<'Competitions' | 'Merch', boolean>> = {
    Competitions: true,
  }
): ReturnType<typeof renderWithProviders> {
  return renderWithProviders(<CompetitionsPage />, {
    initialRoutes: [paths.competitions.path],
    featureFlags,
  })
}
