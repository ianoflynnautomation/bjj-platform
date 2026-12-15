import { useQuery, type UseQueryResult } from '@tanstack/react-query'
import type { AttendancePage } from '@/types/kiosk'
import { getAttendance } from '../api/attendance-api'

export function useAttendance(): UseQueryResult<AttendancePage> {
  return useQuery({
    queryKey: ['admin-attendance'],
    queryFn: getAttendance,
    retry: false,
  })
}
