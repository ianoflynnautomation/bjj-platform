import { API_RESOURCE_ROUTES } from '@/config/api-routes'
import { api } from '@/lib/api-client'
import type { InsightsOptOutDto } from '@/types/insights'

const optOut = API_RESOURCE_ROUTES.meInsightsOptOut

/** The signed-in member's member insights choice. Sent with the account token (#9324). */
export const getInsightsOptOut = (): Promise<InsightsOptOutDto> =>
  api.get(optOut)

export const saveInsightsOptOut = (
  command: InsightsOptOutDto
): Promise<InsightsOptOutDto> => api.put(optOut, command)
