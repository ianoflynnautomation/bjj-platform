import { useQuery, type UseQueryResult } from '@tanstack/react-query'
import { featureLocationsQueryOptions } from '@/features/feature-flags'
import type {
  ClassPage,
  ClassSessionDto,
  MemberDto,
  MemberPage,
  MembershipPage,
  PlanPage,
} from '@/types/gym'
import {
  getClasses,
  getMember,
  getMembers,
  getMemberships,
  getPlans,
  getSessions,
} from '../api/gym-api'
import {
  GYM_CLASSES_KEY,
  GYM_MEMBER_KEY,
  GYM_MEMBERS_KEY,
  GYM_MEMBERSHIPS_KEY,
  GYM_PLANS_KEY,
  GYM_SESSIONS_KEY,
} from '../api/query-keys'

export function useMembers(unpaid: boolean): UseQueryResult<MemberPage> {
  return useQuery({
    queryKey: [...GYM_MEMBERS_KEY, unpaid],
    queryFn: () => getMembers(unpaid),
    retry: false,
  })
}

export function useMember(id: string): UseQueryResult<MemberDto> {
  return useQuery({
    queryKey: [...GYM_MEMBER_KEY, id],
    queryFn: () => getMember(id),
    retry: false,
    enabled: id !== '',
  })
}

export function useMemberships(
  memberId: string
): UseQueryResult<MembershipPage> {
  return useQuery({
    queryKey: [...GYM_MEMBERSHIPS_KEY, memberId],
    queryFn: () => getMemberships(memberId),
    retry: false,
    enabled: memberId !== '',
  })
}

export function usePlans(): UseQueryResult<PlanPage> {
  return useQuery({
    queryKey: GYM_PLANS_KEY,
    queryFn: getPlans,
    retry: false,
  })
}

export function useClasses(): UseQueryResult<ClassPage> {
  return useQuery({
    queryKey: GYM_CLASSES_KEY,
    queryFn: getClasses,
    retry: false,
  })
}

export function useSessions(
  locationIds: string[]
): UseQueryResult<ClassSessionDto[]> {
  return useQuery({
    queryKey: [...GYM_SESSIONS_KEY, ...locationIds],
    queryFn: () =>
      Promise.all(locationIds.map(locationId => getSessions(locationId))).then(
        pages => pages.flat()
      ),
    retry: false,
    enabled: locationIds.length > 0,
  })
}

/** False until the location switches have loaded and Billing is not on there. */
export function useBillingOff(locationId: string | undefined): boolean {
  const located = locationId !== undefined && locationId !== ''
  const locations = useQuery({
    ...featureLocationsQueryOptions(),
    enabled: located,
  })
  if (
    locationId === undefined ||
    locationId === '' ||
    locations.data === undefined
  ) {
    return false
  }
  return locations.data[locationId]?.Billing !== true
}
