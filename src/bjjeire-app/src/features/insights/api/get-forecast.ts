import { API_RESOURCE_ROUTES } from '@/config/api-routes'
import { api } from '@/lib/api-client'
import type { ForecastDto, ForecastWhatIfCommand } from '@/types/insights'
import type {
  FinancialYearEndCommand,
  OrganisationAdminDto,
} from '@/types/organisation'

const forecast = API_RESOURCE_ROUTES.forecastAdmin
const organisation = API_RESOURCE_ROUTES.organisationAdmin

/** Revenue each month to the financial year end, for the locations; none means every one the caller works at (#9310). */
export const getForecast = (locationIds: string[]): Promise<ForecastDto> => {
  const params = new URLSearchParams()
  for (const id of locationIds) {
    params.append('locationId', id)
  }
  return api.get(forecast, { params })
}

/** The forecast with the changed totals beside it. Nothing is saved (#9312). */
export const tryForecast = (
  command: ForecastWhatIfCommand
): Promise<ForecastDto> => api.post(forecast, command)

/** The owner's organisation settings, for the year end's version. */
export const getOrganisationAdmin = (): Promise<OrganisationAdminDto> =>
  api.get(organisation)

export const saveFinancialYearEnd = (
  command: FinancialYearEndCommand
): Promise<OrganisationAdminDto> =>
  api.put(`${organisation}/financial-year-end`, command)
