import { uiContent } from '@/config/ui-content'
import type { AttendanceRowDto } from '@/types/kiosk'
import { formatDublinDateTime } from '@/utils/dublin-time'

const copy = uiContent.kiosk.attendance
const methods: Readonly<Record<string, string>> = copy.methods

export interface ClassAttendance {
  key: string
  label: string
  rows: AttendanceRowDto[]
}

type ClassFields = Pick<
  AttendanceRowDto,
  'sessionId' | 'className' | 'startsAt'
>

/** How the member checked in, in words. */
export function methodLabel(method: string): string {
  return methods[method] ?? method
}

/** The class and when it starts, or that the entry was not a class. */
export function classLabel(row: ClassFields): string {
  if (!row.sessionId) {
    return copy.noClass
  }
  const name = row.className ?? copy.classFallback
  const starts = formatDublinDateTime(row.startsAt)
  return starts === '' ? name : `${name}, ${starts}`
}

/** One group for each class, in the order the rows came. */
export function groupByClass(rows: AttendanceRowDto[]): ClassAttendance[] {
  const groups = new Map<string, ClassAttendance>()
  for (const row of rows) {
    const key = row.sessionId ?? 'none'
    const group = groups.get(key) ?? { key, label: classLabel(row), rows: [] }
    group.rows.push(row)
    groups.set(key, group)
  }
  return [...groups.values()]
}
