import { useQuery, type UseQueryResult } from '@tanstack/react-query'
import type {
  MemberHealthDto,
  MemberInsightsDto,
  MemberInsightsLookBackDto,
} from '@/types/insights'
import {
  getMemberHealth,
  getMemberInsights,
  getMemberInsightsLookBack,
} from '../api/get-member-insights'
import {
  INSIGHTS_LOOK_BACK_KEY,
  INSIGHTS_MEMBER_HEALTH_KEY,
  INSIGHTS_MEMBERS_KEY,
} from '../api/query-keys'

export function useMemberInsights(
  locationId: string
): UseQueryResult<MemberInsightsDto> {
  return useQuery({
    queryKey: [...INSIGHTS_MEMBERS_KEY, locationId],
    queryFn: () => getMemberInsights(locationId),
    retry: false,
  })
}

export function useMemberHealth(
  memberId: string
): UseQueryResult<MemberHealthDto> {
  return useQuery({
    queryKey: [...INSIGHTS_MEMBER_HEALTH_KEY, memberId],
    queryFn: () => getMemberHealth(memberId),
    retry: false,
  })
}

export function useMemberInsightsLookBack(
  locationId: string
): UseQueryResult<MemberInsightsLookBackDto> {
  return useQuery({
    queryKey: [...INSIGHTS_LOOK_BACK_KEY, locationId],
    queryFn: () => getMemberInsightsLookBack(locationId),
    retry: false,
  })
}
