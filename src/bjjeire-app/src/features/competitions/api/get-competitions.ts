import { api } from '@/lib/api-client'
import { API_RESOURCE_ROUTES } from '@/config/api-routes'
import type { PaginatedResponse } from '@/types/common'
import type {
  GetCompetitionsPaginationQuery,
  CompetitionDto,
  CompetitionSummaryDto,
  LeaderboardDto,
} from '@/types/competitions'

export const getCompetitions = ({
  page,
  pageSize,
}: GetCompetitionsPaginationQuery): Promise<
  PaginatedResponse<CompetitionSummaryDto>
> =>
  api.get(API_RESOURCE_ROUTES.competitions, {
    params: { page, pageSize },
  })

export const getCompetition = (slug: string): Promise<CompetitionDto> =>
  api.get(`${API_RESOURCE_ROUTES.competitions}/${encodeURIComponent(slug)}`)

/** Podiums and both rankings (FR-032 to FR-035); winners once finished (FR-040). */
export const getCompetitionLeaderboard = (
  id: string
): Promise<LeaderboardDto> =>
  api.get(
    `${API_RESOURCE_ROUTES.competitions}/${encodeURIComponent(id)}/leaderboard`
  )
