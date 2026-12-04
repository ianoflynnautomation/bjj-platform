import { useQuery, type UseQueryResult } from '@tanstack/react-query'
import { useFeatureFlag } from '@/features/feature-flags'
import { getBjjEireCompetitions } from '@/features/bjjeire-competitions/api/get-bjjeire-competitions'
import type { BjjEireCompetitionSummaryDto } from '@/types/bjjeire-competitions'
import type { PaginatedResponse } from '@/types/common'

/** The API's maximum page size; Competitions shows every upcoming competition on one page. */
const UPCOMING_PAGE_SIZE = 100

/** Shared with the navigation's prefetch, so a hover warms exactly what the page reads. */
export const UPCOMING_BJJEIRE_COMPETITIONS_KEY = [
  'bjjeire-competitions',
  'upcoming',
] as const

export const getUpcomingBjjEireCompetitions = (): Promise<
  PaginatedResponse<BjjEireCompetitionSummaryDto>
> => getBjjEireCompetitions({ page: 1, pageSize: UPCOMING_PAGE_SIZE })

/**
 * Upcoming BJJ Éire competitions, the whole of Competitions since the Irish
 * directory was retired (spec 006, #9006; #3006, research R6). The API already
 * returns only upcoming ones, earliest day first (R3). It makes no request
 * while the BjjEireCompetitions flag is off (#3014).
 */
export function useUpcomingBjjEireCompetitions(): UseQueryResult<
  PaginatedResponse<BjjEireCompetitionSummaryDto>
> {
  const enabled = useFeatureFlag('BjjEireCompetitions')
  return useQuery({
    queryKey: UPCOMING_BJJEIRE_COMPETITIONS_KEY,
    queryFn: getUpcomingBjjEireCompetitions,
    enabled,
    retry: false,
  })
}
