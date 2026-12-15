import { API_RESOURCE_ROUTES } from '@/config/api-routes'
import { api } from '@/lib/api-client'
import type { AttendancePage } from '@/types/kiosk'

/** Attendance at the caller's locations, newest first. */
export const getAttendance = (): Promise<AttendancePage> =>
  api.get(API_RESOURCE_ROUTES.attendanceAdmin, {
    params: { page: 1, pageSize: 20 },
  })
