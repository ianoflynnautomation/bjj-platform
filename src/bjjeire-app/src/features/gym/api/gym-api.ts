import { API_RESOURCE_ROUTES } from '@/config/api-routes'
import { api } from '@/lib/api-client'
import type {
  ClassPage,
  ClassSessionDto,
  ManualPaymentDto,
  MemberDto,
  MemberPage,
  MembershipPage,
  PlanPage,
  RecordPaymentCommand,
} from '@/types/gym'

const members = API_RESOURCE_ROUTES.memberAdmin
const plans = API_RESOURCE_ROUTES.membershipPlanAdmin
const memberships = API_RESOURCE_ROUTES.membershipAdmin
const timetable = API_RESOURCE_ROUTES.timetableAdmin

/** One page of members. `unpaid` keeps those with a pending hand payment. */
export const getMembers = (unpaid: boolean): Promise<MemberPage> =>
  api.get(members, {
    params: { page: 1, pageSize: 100, unpaid },
  })

export const getMember = (id: string): Promise<MemberDto> =>
  api.get(`${members}/${encodeURIComponent(id)}`)

export const getMemberships = (memberId: string): Promise<MembershipPage> =>
  api.get(memberships, { params: { memberId, page: 1, pageSize: 20 } })

export const recordPayment = (
  memberId: string,
  command: RecordPaymentCommand
): Promise<ManualPaymentDto> =>
  api.post(`${members}/${encodeURIComponent(memberId)}/payment`, command)

export const getPlans = (): Promise<PlanPage> =>
  api.get(plans, { params: { page: 1, pageSize: 100 } })

export const getClasses = (): Promise<ClassPage> =>
  api.get(`${timetable}/class`, { params: { page: 1, pageSize: 100 } })

/** Sessions at one location. The API returns a list and requires `locationId`. */
export const getSessions = (locationId: string): Promise<ClassSessionDto[]> =>
  api.get(`${timetable}/session`, { params: { locationId } })
