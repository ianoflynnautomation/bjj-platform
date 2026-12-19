import { useState, type JSX, type SyntheticEvent } from 'react'
import { Button } from '@/components/ui/button/button'
import ErrorState from '@/components/ui/state/error-state'
import { uiContent } from '@/config/ui-content'
import { problemMessage } from '@/features/organisation/utils/problem-message'
import { useStaffLogins } from '@/features/staff/hooks/useStaffLogins'
import type { StaffMeDto } from '@/types/staff'
import type {
  ReportCadence,
  ReportQuery,
  ReportScheduleDto,
} from '@/types/insights'
import {
  useDeleteReportSchedule,
  useReportSchedules,
  useSaveReportSchedule,
} from '../hooks/useReports'
import { fill } from '../utils/dashboard-format'

const copy = uiContent.insights.reports
const scheduleCopy = copy.schedules

interface ReportSchedulesProps {
  query: ReportQuery
  staff: StaffMeDto
  dataTestId?: string
  rowTestId?: string
  formTestId?: string
}

function summary(schedule: ReportScheduleDto): string {
  const report = copy.kinds[schedule.report]
  return schedule.cadence === 'weekly'
    ? fill(scheduleCopy.summaryWeekly, {
        report,
        weekday:
          scheduleCopy.weekdays[schedule.day - 1] ?? String(schedule.day),
      })
    : fill(scheduleCopy.summaryMonthly, { report, day: String(schedule.day) })
}

/**
 * Scheduled emails of a report (#9291). Each recipient's own role and
 * locations are applied when it is sent, so the form only chooses who and when.
 * An owner chooses among owners and managers; a manager sends to themselves.
 */
export const ReportSchedules = function ReportSchedules({
  query,
  staff,
  dataTestId,
  rowTestId,
  formTestId,
}: ReportSchedulesProps): JSX.Element {
  const schedules = useReportSchedules()
  const owner = staff.role === 'OWNER'
  const logins = useStaffLogins(owner)
  const save = useSaveReportSchedule()
  const remove = useDeleteReportSchedule()
  const [name, setName] = useState('')
  const [cadence, setCadence] = useState<ReportCadence>('weekly')
  const [day, setDay] = useState(1)
  const [recipients, setRecipients] = useState<string[]>([staff.id])
  const [message, setMessage] = useState<string | null>(null)

  const candidates = [
    { id: staff.id, label: fill(scheduleCopy.me, { name: staff.displayName }) },
    ...(logins.data?.data ?? [])
      .filter(
        login =>
          login.id !== staff.id &&
          login.state === 'ACTIVE' &&
          (login.role === 'OWNER' || login.role === 'MANAGER')
      )
      .map(login => ({ id: login.id, label: login.displayName })),
  ]

  function toggle(id: string): void {
    setRecipients(current =>
      current.includes(id)
        ? current.filter(each => each !== id)
        : [...current, id]
    )
  }

  function submit(event: SyntheticEvent<HTMLFormElement>): void {
    event.preventDefault()
    if (name.trim() === '') {
      setMessage(scheduleCopy.nameRequired)
      return
    }
    if (recipients.length === 0) {
      setMessage(scheduleCopy.recipientsRequired)
      return
    }
    save.mutate(
      {
        name: name.trim(),
        report: query.report,
        ...(query.report === 'revenue' && query.dimension
          ? { dimension: query.dimension }
          : {}),
        locationIds: query.locationIds,
        recipientStaffIds: recipients,
        cadence,
        day,
      },
      {
        onSuccess: () => {
          setName('')
          setMessage(scheduleCopy.saved)
        },
        onError: failure =>
          setMessage(`${scheduleCopy.saveFailed} ${problemMessage(failure)}`),
      }
    )
  }

  const field =
    'mt-1 block w-full rounded-lg bg-surface-solid px-3 py-2 text-sm text-fg ring-1 ring-hairline focus:outline-none focus-visible:ring-2 focus-visible:ring-ring-focus'
  const days = cadence === 'weekly' ? 7 : 28

  return (
    <section className="space-y-4" data-testid={dataTestId}>
      <header className="space-y-1">
        <h2 className="text-lg font-semibold text-fg">
          {scheduleCopy.heading}
        </h2>
        <p className="text-sm text-fg-subtle">{scheduleCopy.intro}</p>
      </header>
      {schedules.isError && (
        <ErrorState
          message={scheduleCopy.loadFailed}
          onRetry={() => void schedules.refetch()}
        />
      )}
      {schedules.data !== undefined &&
        (schedules.data.length === 0 ? (
          <p className="text-sm text-fg-subtle">{scheduleCopy.empty}</p>
        ) : (
          <ul className="divide-y divide-hairline rounded-xl bg-surface-solid ring-1 ring-hairline">
            {schedules.data.map(schedule => (
              <li
                key={schedule.id}
                className="flex flex-wrap items-center justify-between gap-3 px-4 py-3 text-sm"
                data-testid={rowTestId}
              >
                <span>
                  <span className="block font-medium text-fg">
                    {schedule.name}
                  </span>
                  <span className="block text-fg-muted">
                    {summary(schedule)}
                  </span>
                  {schedule.lastSentPeriod ? (
                    <span className="block text-xs text-fg-subtle">
                      {fill(scheduleCopy.lastSent, {
                        period: schedule.lastSentPeriod,
                      })}
                    </span>
                  ) : null}
                </span>
                <Button
                  variant="outline"
                  size="sm"
                  disabled={remove.isPending}
                  onClick={() =>
                    remove.mutate(schedule.id, {
                      onError: failure =>
                        setMessage(
                          `${scheduleCopy.removeFailed} ${problemMessage(failure)}`
                        ),
                    })
                  }
                >
                  {fill(scheduleCopy.remove, { name: schedule.name })}
                </Button>
              </li>
            ))}
          </ul>
        ))}
      <form
        className="space-y-4 rounded-xl bg-surface-solid p-4 ring-1 ring-hairline"
        onSubmit={submit}
        noValidate
        data-testid={formTestId}
      >
        <h3 className="text-base font-semibold text-fg">{scheduleCopy.add}</h3>
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
          <label
            className="text-sm font-medium text-fg"
            htmlFor="schedule-name"
          >
            {scheduleCopy.name}
            <input
              id="schedule-name"
              className={field}
              maxLength={80}
              value={name}
              onChange={event => setName(event.target.value)}
            />
          </label>
          <label
            className="text-sm font-medium text-fg"
            htmlFor="schedule-cadence"
          >
            {scheduleCopy.cadence}
            <select
              id="schedule-cadence"
              className={field}
              value={cadence}
              onChange={event => {
                setCadence(event.target.value as ReportCadence)
                setDay(1)
              }}
            >
              <option value="weekly">{scheduleCopy.cadences.weekly}</option>
              <option value="monthly">{scheduleCopy.cadences.monthly}</option>
            </select>
          </label>
          <label className="text-sm font-medium text-fg" htmlFor="schedule-day">
            {cadence === 'weekly'
              ? scheduleCopy.weekday
              : scheduleCopy.dayOfMonth}
            <select
              id="schedule-day"
              className={field}
              value={day}
              onChange={event => setDay(Number(event.target.value))}
            >
              {Array.from({ length: days }, (_, index) => index + 1).map(
                value => (
                  <option key={value} value={value}>
                    {cadence === 'weekly'
                      ? scheduleCopy.weekdays[value - 1]
                      : value}
                  </option>
                )
              )}
            </select>
          </label>
        </div>
        <fieldset className="space-y-2">
          <legend className="text-sm font-medium text-fg">
            {scheduleCopy.recipients}
          </legend>
          {candidates.map(candidate => (
            <label
              key={candidate.id}
              className="flex items-center gap-2 text-sm text-fg"
            >
              <input
                type="checkbox"
                className="size-4 accent-accent"
                checked={recipients.includes(candidate.id)}
                onChange={() => toggle(candidate.id)}
              />
              {candidate.label}
            </label>
          ))}
        </fieldset>
        {message !== null && (
          <p className="text-sm text-fg-muted" role="status">
            {message}
          </p>
        )}
        <Button type="submit" disabled={save.isPending}>
          {scheduleCopy.save}
        </Button>
      </form>
    </section>
  )
}
