import { API_RESOURCE_ROUTES } from '@/config/api-routes'
import { api } from '@/lib/api-client'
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

const reports = API_RESOURCE_ROUTES.reportAdmin
const analytics = API_RESOURCE_ROUTES.attendanceAnalyticsAdmin

/** The period and locations as query parameters; each location is its own `locationId`. */
function periodParams(query: AnalyticsQuery): URLSearchParams {
  const params = new URLSearchParams({ from: query.from, to: query.to })
  for (const id of query.locationIds) {
    params.append('locationId', id)
  }
  return params
}

function reportParams(query: ReportQuery): URLSearchParams {
  const params = periodParams(query)
  if (query.report === 'revenue' && query.dimension) {
    params.set('dimension', query.dimension)
  }
  return params
}

/** One report for a period and locations (#9290). */
export const getReport = (query: ReportQuery): Promise<ReportDto> =>
  api.get(`${reports}/${query.report}`, { params: reportParams(query) })

/** The records behind one report row, read by the row's own rule (FR-081). */
export const getReportDrilldown = (
  query: ReportQuery,
  row: ReportRowDto
): Promise<ReportDrilldownDto> => {
  const params = periodParams(query)
  params.set('metric', row.metric)
  if (row.dimension) {
    params.set('dimension', row.dimension)
  }
  if (row.key) {
    params.set('key', row.key)
  }
  if (row.currency) {
    params.set('currency', row.currency)
  }
  return api.get(`${reports}/drilldown`, { params })
}

/** The report as CSV text, for a download built in the browser: the request needs the staff token (#9291). */
export const exportReport = (query: ReportQuery): Promise<string> =>
  api.get(`${reports}/${query.report}/export`, {
    params: reportParams(query),
    responseType: 'text',
  })

export const getReportSchedules = (): Promise<ReportScheduleDto[]> =>
  api.get(`${reports}/schedule`)

export const saveReportSchedule = (
  command: ReportScheduleCommand
): Promise<ReportScheduleDto> => api.post(`${reports}/schedule`, command)

export const deleteReportSchedule = (id: string): Promise<void> =>
  api.delete(`${reports}/schedule/${encodeURIComponent(id)}`)

/** Check-ins by weekday and hour, and by month, per location (#9300). */
export const getPeakHours = (query: AnalyticsQuery): Promise<PeakHoursDto> =>
  api.get(`${analytics}/peak-hours`, { params: periodParams(query) })

/** Each class's average fill, trend and status against the chosen levels (#9301). */
export const getClassFill = (
  query: AnalyticsQuery,
  below: number,
  fills: number
): Promise<ClassFillReportDto> => {
  const params = periodParams(query)
  params.set('below', String(below))
  params.set('fills', String(fills))
  return api.get(`${analytics}/classes`, { params })
}
