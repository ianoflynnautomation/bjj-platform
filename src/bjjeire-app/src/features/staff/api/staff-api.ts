import { API_RESOURCE_ROUTES } from '@/config/api-routes'
import { api } from '@/lib/api-client'
import type { PaginatedResponse } from '@/types/common'
import type {
  CreateSupportGrantCommand,
  InviteStaffCommand,
  StaffLoginDto,
  SupportActionDto,
  SupportGrantDto,
  UpdateStaffCommand,
} from '@/types/staff'

const logins = API_RESOURCE_ROUTES.staffAdminLogins
const grants = API_RESOURCE_ROUTES.staffAdminSupportGrants
const one = (base: string, id: string): string =>
  `${base}/${encodeURIComponent(id)}`

/** Invited and active staff, by name. One page is the API maximum. */
export const getStaffLogins = (): Promise<PaginatedResponse<StaffLoginDto>> =>
  api.get(logins, { params: { page: 1, pageSize: 100 } })

export const inviteStaff = (
  command: InviteStaffCommand
): Promise<StaffLoginDto> => api.post(logins, command)

export const updateStaff = (
  id: string,
  command: UpdateStaffCommand
): Promise<StaffLoginDto> => api.put(one(logins, id), command)

export const removeStaff = (id: string): Promise<void> =>
  api.delete(one(logins, id))

export const reinviteStaff = (id: string): Promise<StaffLoginDto> =>
  api.post(`${one(logins, id)}/invite`)

/** Support access given, newest first. */
export const getSupportGrants = (): Promise<
  PaginatedResponse<SupportGrantDto>
> => api.get(grants, { params: { page: 1, pageSize: 100 } })

export const createSupportGrant = (
  command: CreateSupportGrantCommand
): Promise<SupportGrantDto> => api.post(grants, command)

export const endSupportGrant = (id: string): Promise<SupportGrantDto> =>
  api.post(`${one(grants, id)}/end`)

/** Every request made under the grant, oldest first. One page is the API maximum. */
export const getSupportActions = (
  id: string
): Promise<PaginatedResponse<SupportActionDto>> =>
  api.get(`${one(grants, id)}/action`, { params: { page: 1, pageSize: 100 } })
