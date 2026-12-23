import {
  useMutation,
  useQuery,
  useQueryClient,
  type UseMutationResult,
  type UseQueryResult,
} from '@tanstack/react-query'
import { ACCESS_LOG_KEY } from '@/features/access/api/query-keys'
import type {
  AttendancePage,
  CheckInResultDto,
  RefusalDto,
} from '@/types/kiosk'
import {
  getAttendance,
  getMemberAttendance,
  getRefusals,
  overrideRefusal,
} from '../api/attendance-api'
import { ATTENDANCE_KEY, REFUSALS_KEY } from '../api/query-keys'

/** The desk sees a refusal at the tablet without reloading the page. */
const REFUSALS_REFRESH_MS = 15_000

interface OverrideInput {
  id: string
  reason: string
}

export function useAttendance(): UseQueryResult<AttendancePage> {
  return useQuery({
    queryKey: ATTENDANCE_KEY,
    queryFn: getAttendance,
    retry: false,
  })
}

export function useMemberAttendance(
  memberId: string
): UseQueryResult<AttendancePage> {
  return useQuery({
    queryKey: [...ATTENDANCE_KEY, memberId],
    queryFn: () => getMemberAttendance(memberId),
    retry: false,
  })
}

export function useRefusals(): UseQueryResult<RefusalDto[]> {
  return useQuery({
    queryKey: REFUSALS_KEY,
    queryFn: getRefusals,
    refetchInterval: REFUSALS_REFRESH_MS,
    retry: false,
  })
}

export function useOverrideRefusal(): UseMutationResult<
  CheckInResultDto,
  Error,
  OverrideInput
> {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ id, reason }: OverrideInput) => overrideRefusal(id, reason),
    onSuccess: () =>
      Promise.all([
        queryClient.invalidateQueries({ queryKey: REFUSALS_KEY }),
        queryClient.invalidateQueries({ queryKey: ATTENDANCE_KEY }),
        queryClient.invalidateQueries({ queryKey: ACCESS_LOG_KEY }),
      ]),
  })
}
