import { useQuery, type UseQueryResult } from '@tanstack/react-query'
import { useFeatureFlag } from '@/features/feature-flags'
import { getCompetitions } from '@/features/competitions/api/get-competitions'
import type { CompetitionSummaryDto } from '@/types/competitions'
import type { PaginatedResponse } from '@/types/common'

/** The API's maximum page size; Competitions shows every upcoming competition on one page. */
const UPCOMING_PAGE_SIZE = 100

/** Shared with the navigation's prefetch, so a hover warms exactly what the page reads. */
export const UPCOMING_COMPETITIONS_KEY = ['competitions', 'upcoming'] as const

export const getUpcomingCompetitions = (): Promise<
  PaginatedResponse<CompetitionSummaryDto>
> => getCompetitions({ page: 1, pageSize: UPCOMING_PAGE_SIZE })

/**
 * Upcoming BJJ Éire competitions, the whole of Competitions since the Irish
 * directory was retired (spec 006, #9006; #3006, research R6). The API already
 * returns only upcoming ones, earliest day first (R3). It makes no request
 * while the Competitions flag is off (#3014).
 */
export function useUpcomingCompetitions(): UseQueryResult<
  PaginatedResponse<CompetitionSummaryDto>
> {
  const enabled = useFeatureFlag('Competitions')
  return useQuery({
    queryKey: UPCOMING_COMPETITIONS_KEY,
    queryFn: getUpcomingCompetitions,
    enabled,
    retry: false,
  })
}
