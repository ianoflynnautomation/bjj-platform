import { useQuery } from '@tanstack/react-query'
import { isAxiosError } from 'axios'
import { getCompetition } from '@/features/competitions/api/get-competitions'
import type { CompetitionDto } from '@/types/competitions'
import { formatFetchError } from '@/utils/error-utils'

export interface UseCompetitionResult {
  competition: CompetitionDto | undefined
  isLoading: boolean
  /** The API has no public competition at this slug: unknown, or still a draft. */
  isNotFound: boolean
  error: Error | null
  formattedErrorMessage: string
  refetch: () => unknown
}

export function useCompetition(slug: string): UseCompetitionResult {
  const { data, isLoading, error, refetch } = useQuery<CompetitionDto>({
    queryKey: ['competition', slug],
    queryFn: () => getCompetition(slug),
    enabled: slug !== '',
  })
  const isNotFound =
    slug === '' || (isAxiosError(error) && error.response?.status === 404)

  return {
    competition: data,
    isLoading,
    isNotFound,
    error,
    formattedErrorMessage: formatFetchError(error),
    refetch,
  }
}
