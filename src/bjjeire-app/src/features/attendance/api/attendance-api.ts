import { API_RESOURCE_ROUTES } from '@/config/api-routes'
import { api } from '@/lib/api-client'
import type {
  AttendancePage,
  CheckInResultDto,
  RefusalDto,
} from '@/types/kiosk'

const PAGE_SIZE = 100

/** Attendance at the caller's locations, newest first. */
export const getAttendance = (): Promise<AttendancePage> =>
  api.get(API_RESOURCE_ROUTES.attendanceAdmin, {
    params: { page: 1, pageSize: PAGE_SIZE },
  })

/** One member's attendance at the caller's locations, newest first. */
export const getMemberAttendance = (
  memberId: string
): Promise<AttendancePage> =>
  api.get(API_RESOURCE_ROUTES.attendanceAdmin, {
    params: { page: 1, pageSize: PAGE_SIZE, memberId },
  })

/** Refusals of the last day that staff can still override. */
export const getRefusals = (): Promise<RefusalDto[]> =>
  api.get(`${API_RESOURCE_ROUTES.attendanceAdmin}/refusal`)

export const overrideRefusal = (
  id: string,
  reason: string
): Promise<CheckInResultDto> =>
  api.post(`${API_RESOURCE_ROUTES.attendanceAdmin}/${id}/override`, { reason })
