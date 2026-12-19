import { API_RESOURCE_ROUTES } from '@/config/api-routes'
import { api } from '@/lib/api-client'
import type {
  MemberHealthDto,
  MemberInsightsDto,
  MemberInsightsLookBackDto,
} from '@/types/insights'

const insights = API_RESOURCE_ROUTES.memberInsightsAdmin

function scope(locationId: string): { params: URLSearchParams } {
  const params = new URLSearchParams()
  if (locationId !== '') {
    params.append('locationId', locationId)
  }
  return { params }
}

/** Members' health labels at a location, or every one the caller works at (#9320). */
export const getMemberInsights = (
  locationId: string
): Promise<MemberInsightsDto> => api.get(insights, scope(locationId))

/** One member's health view, with a drafted message when drifting (#9321). */
export const getMemberHealth = (memberId: string): Promise<MemberHealthDto> =>
  api.get(`${insights}/member/${encodeURIComponent(memberId)}`)

/** How many members labelled drifting 90 to 180 days ago cancelled (#9323). */
export const getMemberInsightsLookBack = (
  locationId: string
): Promise<MemberInsightsLookBackDto> =>
  api.get(`${insights}/look-back`, scope(locationId))
