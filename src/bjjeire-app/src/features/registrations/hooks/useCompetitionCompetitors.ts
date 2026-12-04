import { useQuery, type UseQueryResult } from '@tanstack/react-query'
import type { DivisionCompetitorsDto } from '@/types/registrations'
import { getCompetitionCompetitors } from '../api/registration-api'
import { competitionCompetitorsKey } from '../api/query-keys'

/** The public competitor list of a competition. */
export function useCompetitionCompetitors(
  competitionId: string
): UseQueryResult<DivisionCompetitorsDto[]> {
  return useQuery({
    queryKey: competitionCompetitorsKey(competitionId),
    queryFn: () => getCompetitionCompetitors(competitionId),
  })
}
