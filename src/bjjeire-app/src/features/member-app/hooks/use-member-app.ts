import {
  useMutation,
  useQuery,
  useQueryClient,
  type UseMutationResult,
  type UseQueryResult,
} from '@tanstack/react-query'
import type {
  ClassSessionDto,
  MembershipDto,
  MembershipPlanDto,
} from '@/types/gym'
import type { BookingDto } from '@/types/booking'
import type {
  AthleteOrganisations,
  CheckInCode,
  NotificationKinds,
  PushSubscriptionDto,
} from '@/types/member-app'
import {
  getCheckInCode,
  getHomeBookings,
  getMyMemberships,
  getNotificationKinds,
  getOrganisations,
  getPublicPlans,
  getPushSubscriptions,
  getTimetable,
  saveNotificationKinds,
  saveSubscriptionKinds,
} from '../api/member-app-api'
import {
  CHECK_IN_CODE_KEY,
  HOME_BOOKINGS_KEY,
  MEMBER_TIMETABLE_KEY,
  MY_MEMBERSHIPS_KEY,
  NOTIFICATION_KINDS_KEY,
  ORGANISATIONS_KEY,
  PUBLIC_PLANS_KEY,
  PUSH_SUBSCRIPTIONS_KEY,
} from '../api/query-keys'

export function useNotificationKinds(): UseQueryResult<NotificationKinds> {
  return useQuery({
    queryKey: NOTIFICATION_KINDS_KEY,
    queryFn: getNotificationKinds,
    retry: false,
  })
}

export function usePushSubscriptions(): UseQueryResult<PushSubscriptionDto[]> {
  return useQuery({
    queryKey: PUSH_SUBSCRIPTIONS_KEY,
    queryFn: getPushSubscriptions,
    retry: false,
  })
}

/** Writes the email switches and every phone, so one "off" reaches both. */
export function useSaveNotificationKinds(): UseMutationResult<
  void,
  Error,
  NotificationKinds
> {
  const client = useQueryClient()
  return useMutation({
    mutationFn: async (kinds: NotificationKinds) => {
      await saveNotificationKinds(kinds)
      const phones =
        client.getQueryData<PushSubscriptionDto[]>(PUSH_SUBSCRIPTIONS_KEY) ?? []
      await Promise.all(
        phones.map(phone => saveSubscriptionKinds(phone.id, kinds))
      )
    },
    onSuccess: async () => {
      await Promise.all([
        client.invalidateQueries({ queryKey: NOTIFICATION_KINDS_KEY }),
        client.invalidateQueries({ queryKey: PUSH_SUBSCRIPTIONS_KEY }),
      ])
    },
  })
}

export function useOrganisations(): UseQueryResult<AthleteOrganisations> {
  return useQuery({
    queryKey: ORGANISATIONS_KEY,
    queryFn: getOrganisations,
    retry: false,
  })
}

export function useCheckInCode(enabled: boolean): UseQueryResult<CheckInCode> {
  return useQuery({
    queryKey: CHECK_IN_CODE_KEY,
    queryFn: getCheckInCode,
    enabled,
    retry: false,
  })
}

export function useHomeBookings(
  enabled: boolean
): UseQueryResult<BookingDto[]> {
  return useQuery({
    queryKey: HOME_BOOKINGS_KEY,
    queryFn: getHomeBookings,
    enabled,
    retry: false,
  })
}

export function useMyMemberships(): UseQueryResult<MembershipDto[]> {
  return useQuery({
    queryKey: MY_MEMBERSHIPS_KEY,
    queryFn: getMyMemberships,
    retry: false,
  })
}

export function useMemberTimetable(
  locationIds: string[]
): UseQueryResult<ClassSessionDto[]> {
  return useQuery({
    queryKey: [...MEMBER_TIMETABLE_KEY, ...locationIds],
    queryFn: () =>
      Promise.all(locationIds.map(id => getTimetable(id))).then(lists =>
        lists.flat().sort((a, b) => a.startsAt.localeCompare(b.startsAt))
      ),
    enabled: locationIds.length > 0,
    retry: false,
  })
}

export function usePublicPlans(): UseQueryResult<MembershipPlanDto[]> {
  return useQuery({
    queryKey: PUBLIC_PLANS_KEY,
    queryFn: () => getPublicPlans().then(page => page.data),
    retry: false,
  })
}
