import { useQuery } from '@tanstack/react-query'
import { useFeatureFlag } from '@/features/feature-flags'
import { useDebounce } from '@/hooks/useDebounce'
import { getAcademySuggestions } from '../api/get-academy-suggestions'

/** The API's bounds on the query, after trimming (#9013). */
export const ACADEMY_QUERY_MIN = 2
export const ACADEMY_QUERY_MAX = 40

const DEBOUNCE_MS = 250

/**
 * Academy names to offer while someone types one (#9013). Asks from two
 * characters, after a pause in typing, and never while BJJ Éire competitions
 * are off. A failed request offers nothing: the typed text still saves.
 */
export function useAcademySuggestions(typed: string): string[] {
  const enabled = useFeatureFlag('BjjEireCompetitions')
  const query = useDebounce(typed.trim(), DEBOUNCE_MS)
  const asks =
    enabled &&
    query.length >= ACADEMY_QUERY_MIN &&
    query.length <= ACADEMY_QUERY_MAX
  const { data } = useQuery({
    queryKey: ['academy-suggestions', query.toLowerCase()],
    queryFn: () => getAcademySuggestions(query),
    enabled: asks,
    staleTime: 5 * 60 * 1000,
    retry: false,
  })
  return asks ? (data ?? []).map(suggestion => suggestion.name) : []
}
