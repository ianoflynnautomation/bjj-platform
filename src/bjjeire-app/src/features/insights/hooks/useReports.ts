import {
  skipToken,
  useMutation,
  useQuery,
  useQueryClient,
  type UseMutationResult,
  type UseQueryResult,
} from '@tanstack/react-query'
import type {
  AnalyticsQuery,
  ClassFillReportDto,
  PeakHoursDto,
  ReportDrilldownDto,
  ReportDto,
  ReportQuery,
  ReportRowDto,
  ReportScheduleCommand,
  ReportScheduleDto,
} from '@/types/insights'
import {
  deleteReportSchedule,
  getClassFill,
  getPeakHours,
  getReport,
  getReportDrilldown,
  getReportSchedules,
  saveReportSchedule,
} from '../api/get-reports'
import {
  INSIGHTS_CLASS_FILL_KEY,
  INSIGHTS_PEAK_HOURS_KEY,
  INSIGHTS_REPORT_DRILLDOWN_KEY,
  INSIGHTS_REPORT_KEY,
  INSIGHTS_SCHEDULES_KEY,
} from '../api/query-keys'

export function useReport(query: ReportQuery): UseQueryResult<ReportDto> {
  return useQuery({
    queryKey: [...INSIGHTS_REPORT_KEY, query],
    queryFn: () => getReport(query),
    retry: false,
  })
}

/** The records behind one row; nothing is read until a row is chosen. */
export function useReportDrilldown(
  query: ReportQuery,
  row: ReportRowDto | null
): UseQueryResult<ReportDrilldownDto> {
  return useQuery({
    queryKey: [
      ...INSIGHTS_REPORT_DRILLDOWN_KEY,
      query,
      row?.metric,
      row?.dimension,
      row?.key,
      row?.currency,
    ],
    queryFn:
      row === null
        ? skipToken
        : (): Promise<ReportDrilldownDto> => getReportDrilldown(query, row),
    retry: false,
  })
}

export function useReportSchedules(): UseQueryResult<ReportScheduleDto[]> {
  return useQuery({
    queryKey: INSIGHTS_SCHEDULES_KEY,
    queryFn: getReportSchedules,
    retry: false,
  })
}

export function useSaveReportSchedule(): UseMutationResult<
  ReportScheduleDto,
  Error,
  ReportScheduleCommand
> {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: saveReportSchedule,
    onSuccess: () =>
      queryClient.invalidateQueries({ queryKey: INSIGHTS_SCHEDULES_KEY }),
  })
}

export function useDeleteReportSchedule(): UseMutationResult<
  void,
  Error,
  string
> {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: deleteReportSchedule,
    onSuccess: () =>
      queryClient.invalidateQueries({ queryKey: INSIGHTS_SCHEDULES_KEY }),
  })
}

export function usePeakHours(
  query: AnalyticsQuery
): UseQueryResult<PeakHoursDto> {
  return useQuery({
    queryKey: [...INSIGHTS_PEAK_HOURS_KEY, query],
    queryFn: () => getPeakHours(query),
    retry: false,
  })
}

export function useClassFill(
  query: AnalyticsQuery,
  below: number,
  fills: number
): UseQueryResult<ClassFillReportDto> {
  return useQuery({
    queryKey: [...INSIGHTS_CLASS_FILL_KEY, query, below, fills],
    queryFn: () => getClassFill(query, below, fills),
    retry: false,
  })
}
