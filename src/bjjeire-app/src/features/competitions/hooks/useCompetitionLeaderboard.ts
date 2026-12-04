import { useQuery, type UseQueryResult } from '@tanstack/react-query'
import type { LeaderboardDto } from '@/types/competitions'
import { getCompetitionLeaderboard } from '../api/get-competitions'

/** Query key of a competition's public leaderboard. */
export const competitionLeaderboardKey = (id: string) =>
  ['competition-leaderboard', id] as const

/** The public leaderboard of a competition (FR-032 to FR-035, FR-040). */
export function useCompetitionLeaderboard(
  competitionId: string
): UseQueryResult<LeaderboardDto> {
  return useQuery({
    queryKey: competitionLeaderboardKey(competitionId),
    queryFn: () => getCompetitionLeaderboard(competitionId),
  })
}
