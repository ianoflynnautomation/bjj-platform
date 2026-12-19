import {
  useMutation,
  useQuery,
  useQueryClient,
  type UseMutationResult,
  type UseQueryResult,
} from '@tanstack/react-query'
import type { InsightsOptOutDto } from '@/types/insights'
import {
  getInsightsOptOut,
  saveInsightsOptOut,
} from '../api/insights-opt-out-api'
import { INSIGHTS_OPT_OUT_KEY } from '../api/query-keys'

export function useInsightsOptOut(): UseQueryResult<InsightsOptOutDto> {
  return useQuery({
    queryKey: INSIGHTS_OPT_OUT_KEY,
    queryFn: getInsightsOptOut,
    retry: false,
  })
}

export function useSaveInsightsOptOut(): UseMutationResult<
  InsightsOptOutDto,
  unknown,
  InsightsOptOutDto
> {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: saveInsightsOptOut,
    onSuccess: saved => {
      queryClient.setQueryData(INSIGHTS_OPT_OUT_KEY, saved)
    },
  })
}
