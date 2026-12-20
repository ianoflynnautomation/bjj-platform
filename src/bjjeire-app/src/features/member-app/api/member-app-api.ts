import { isAxiosError } from 'axios'
import { API_RESOURCE_ROUTES } from '@/config/api-routes'
import { api } from '@/lib/api-client'
import type { PaginatedResponse } from '@/types/common'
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
  SubscribeCommand,
} from '@/types/member-app'

export const getNotificationKinds = (): Promise<NotificationKinds> =>
  api.get(API_RESOURCE_ROUTES.meNotificationKinds)

export const saveNotificationKinds = (
  kinds: NotificationKinds
): Promise<NotificationKinds> =>
  api.put(API_RESOURCE_ROUTES.meNotificationKinds, kinds)

export const getPushSubscriptions = (): Promise<PushSubscriptionDto[]> =>
  api.get(API_RESOURCE_ROUTES.mePush)

export const saveSubscriptionKinds = (
  id: string,
  kinds: NotificationKinds
): Promise<PushSubscriptionDto> =>
  api.put(
    `${API_RESOURCE_ROUTES.mePush}/${encodeURIComponent(id)}/kinds`,
    kinds
  )

/**
 * Stores this phone. The same endpoint again is 409 and does not refresh the
 * keys, so a repeat removes the old row and posts once more.
 */
export async function registerPhone(command: SubscribeCommand): Promise<void> {
  try {
    await api.post(API_RESOURCE_ROUTES.mePush, command)
  } catch (error) {
    if (!isAxiosError(error) || error.response?.status !== 409) {
      throw error
    }
    const existing = await getPushSubscriptions()
    const match = existing.find(item => item.endpoint === command.endpoint)
    if (match) {
      await api.delete(
        `${API_RESOURCE_ROUTES.mePush}/${encodeURIComponent(match.id)}`
      )
    }
    await api.post(API_RESOURCE_ROUTES.mePush, command)
  }
}

export const getOrganisations = (): Promise<AthleteOrganisations> =>
  api.get(API_RESOURCE_ROUTES.meOrganisations)

export const getCheckInCode = (): Promise<CheckInCode> =>
  api.get(API_RESOURCE_ROUTES.meCheckIn)

export const getMyMemberships = (): Promise<MembershipDto[]> =>
  api.get(API_RESOURCE_ROUTES.meMembership)

export const getHomeBookings = (): Promise<BookingDto[]> =>
  api.get(API_RESOURCE_ROUTES.meBooking)

export const getTimetable = (locationId: string): Promise<ClassSessionDto[]> =>
  api.get(API_RESOURCE_ROUTES.timetable, { params: { locationId } })

export const getPublicPlans = (): Promise<
  PaginatedResponse<MembershipPlanDto>
> =>
  api.get(API_RESOURCE_ROUTES.membershipPlans, {
    params: { page: 1, pageSize: 100 },
  })
