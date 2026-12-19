import {
  useMutation,
  useQuery,
  useQueryClient,
  type UseMutationResult,
  type UseQueryResult,
} from '@tanstack/react-query'
import type { ForecastDto, ForecastWhatIfCommand } from '@/types/insights'
import type {
  FinancialYearEndCommand,
  OrganisationAdminDto,
} from '@/types/organisation'
import {
  getForecast,
  getOrganisationAdmin,
  saveFinancialYearEnd,
  tryForecast,
} from '../api/get-forecast'
import {
  INSIGHTS_FORECAST_KEY,
  INSIGHTS_ORGANISATION_KEY,
} from '../api/query-keys'

export function useForecast(
  locationIds: string[]
): UseQueryResult<ForecastDto> {
  return useQuery({
    queryKey: [...INSIGHTS_FORECAST_KEY, locationIds],
    queryFn: () => getForecast(locationIds),
    retry: false,
  })
}

/** Tries changes against the forecast; the answer is shown and never cached. */
export function useTryForecast(): UseMutationResult<
  ForecastDto,
  unknown,
  ForecastWhatIfCommand
> {
  return useMutation({ mutationFn: tryForecast })
}

/** The organisation settings, read only for the owner, who sets the year end. */
export function useOrganisationAdmin(
  enabled: boolean
): UseQueryResult<OrganisationAdminDto> {
  return useQuery({
    queryKey: INSIGHTS_ORGANISATION_KEY,
    queryFn: getOrganisationAdmin,
    retry: false,
    enabled,
  })
}

/** Saves the year end, then reads the forecast again, since it runs to it. */
export function useSaveFinancialYearEnd(): UseMutationResult<
  OrganisationAdminDto,
  unknown,
  FinancialYearEndCommand
> {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: saveFinancialYearEnd,
    onSuccess: saved => {
      queryClient.setQueryData(INSIGHTS_ORGANISATION_KEY, saved)
      void queryClient.invalidateQueries({ queryKey: INSIGHTS_FORECAST_KEY })
    },
  })
}
