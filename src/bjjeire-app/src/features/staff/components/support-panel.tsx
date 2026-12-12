import { useState, type JSX, type SyntheticEvent } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Button } from '@/components/ui/button/button'
import { FormField } from '@/components/ui/form/form-field'
import { uiContent } from '@/config/ui-content'
import { StaffTestIds } from '@/constants/staffDataTestIds'
import type { SupportGrantDto } from '@/types/staff'
import {
  createSupportGrant,
  endSupportGrant,
  getSupportActions,
} from '../api/staff-api'
import { SUPPORT_GRANTS_KEY, supportActionsKey } from '../api/query-keys'
import { useSupportGrants } from '../hooks/useStaffLogins'
import { problemMessage } from '../utils/problem-message'

const copy = uiContent.staff.support

function when(value: string): string {
  return new Date(value).toLocaleString()
}

interface GrantActionsProps {
  grantId: string
}

/** Every request the operator made under one grant, oldest first (#9106). */
const GrantActions = function GrantActions({
  grantId,
}: GrantActionsProps): JSX.Element {
  const actions = useQuery({
    queryKey: supportActionsKey(grantId),
    queryFn: () => getSupportActions(grantId),
    retry: false,
  })
  const rows = actions.data?.data ?? []
  if (actions.isError) {
    return (
      <p role="alert" className="text-sm text-danger-600 dark:text-danger-400">
        {copy.loadFailed}
      </p>
    )
  }
  if (actions.isSuccess && rows.length === 0) {
    return <p className="text-sm text-fg-muted">{copy.noActions}</p>
  }
  return (
    <ol
      aria-label={copy.actionsLabel}
      className="space-y-1 text-sm text-fg-muted"
      data-testid={StaffTestIds.SUPPORT_ACTIONS}
    >
      {rows.map(action => (
        <li key={`${action.at}-${action.action}-${action.entityType}`}>
          {`${when(action.at)} · ${action.action} · ${action.entityType}${action.entityId ? ` ${action.entityId}` : ''}`}
        </li>
      ))}
    </ol>
  )
}

interface GrantRowProps {
  grant: SupportGrantDto
  onEnd: (id: string) => void
  ending: boolean
}

const GrantRow = function GrantRow({
  grant,
  onEnd,
  ending,
}: GrantRowProps): JSX.Element {
  const [open, setOpen] = useState(false)
  const status = grant.live
    ? copy.live.replace('{endsAt}', when(grant.endsAt))
    : copy.ended.replace('{endedAt}', when(grant.endedAt ?? grant.endsAt))
  return (
    <li className="space-y-2 px-4 py-3" data-testid={StaffTestIds.SUPPORT_ROW}>
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <p className="font-semibold text-fg">{grant.operatorEmail}</p>
          <p className="text-sm text-fg-muted">{`${grant.reason} · ${status}`}</p>
        </div>
        <div className="flex flex-wrap gap-2">
          <Button
            type="button"
            variant="outline"
            size="sm"
            aria-expanded={open}
            onClick={() => setOpen(current => !current)}
          >
            {open ? copy.hideActions : copy.showActions}
          </Button>
          {grant.live && (
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={ending}
              onClick={() => onEnd(grant.id)}
              data-testid={StaffTestIds.SUPPORT_END}
            >
              {ending ? copy.ending : copy.end}
            </Button>
          )}
        </div>
      </div>
      {open && <GrantActions grantId={grant.id} />}
    </li>
  )
}

interface FormErrors {
  operatorEmail?: string
  reason?: string
  hours?: string
}

/** Support access the owner gives a platform operator, at most 8 hours, ended at any time (#9106). */
export const SupportPanel = function SupportPanel(): JSX.Element {
  const queryClient = useQueryClient()
  const grants = useSupportGrants(true)
  const [operatorEmail, setOperatorEmail] = useState('')
  const [reason, setReason] = useState('')
  const [hours, setHours] = useState('2')
  const [errors, setErrors] = useState<FormErrors>({})
  const [error, setError] = useState<string | null>(null)
  const [notice, setNotice] = useState<string | null>(null)

  function refresh(): void {
    void queryClient.invalidateQueries({ queryKey: SUPPORT_GRANTS_KEY })
  }

  const create = useMutation({
    mutationFn: createSupportGrant,
    onSuccess: () => {
      refresh()
      setOperatorEmail('')
      setReason('')
      setHours('2')
      setError(null)
      setNotice(copy.granted)
    },
    onError: failure => setError(problemMessage(failure)),
  })
  const end = useMutation({
    mutationFn: endSupportGrant,
    onSuccess: refresh,
    onError: failure => setError(problemMessage(failure)),
  })

  function handleSubmit(event: SyntheticEvent<HTMLFormElement>): void {
    event.preventDefault()
    const found: FormErrors = {}
    if (!/^[^\s@]+@[^\s@]+$/u.test(operatorEmail.trim())) {
      found.operatorEmail = copy.validation.operatorEmail
    }
    if (reason.trim() === '') {
      found.reason = copy.validation.reason
    }
    const count = Number(hours)
    if (!Number.isInteger(count) || count < 1 || count > 8) {
      found.hours = copy.validation.hours
    }
    setErrors(found)
    if (Object.keys(found).length > 0) {
      return
    }
    setNotice(null)
    create.mutate({
      operatorEmail: operatorEmail.trim(),
      reason: reason.trim(),
      hours: count,
    })
  }

  const rows = grants.data?.data ?? []

  return (
    <section
      aria-labelledby="support-heading"
      className="space-y-4"
      data-testid={StaffTestIds.SUPPORT}
    >
      <h2 id="support-heading" className="text-xl font-bold text-fg">
        {copy.heading}
      </h2>
      <p className="text-sm text-fg-subtle">{copy.intro}</p>
      {grants.isError && (
        <p
          role="alert"
          className="text-sm text-danger-600 dark:text-danger-400"
        >
          {copy.loadFailed}
        </p>
      )}
      {grants.isSuccess && rows.length === 0 && (
        <p className="text-sm text-fg-muted">{copy.empty}</p>
      )}
      {rows.length > 0 && (
        <ul
          aria-label={copy.listLabel}
          className="divide-y divide-hairline rounded-xl bg-surface-solid ring-1 ring-hairline"
          data-testid={StaffTestIds.SUPPORT_LIST}
        >
          {rows.map(grant => (
            <GrantRow
              key={grant.id}
              grant={grant}
              onEnd={id => end.mutate(id)}
              ending={end.isPending && end.variables === grant.id}
            />
          ))}
        </ul>
      )}
      <form
        noValidate
        onSubmit={handleSubmit}
        className="max-w-xl space-y-4"
        aria-labelledby="support-form-heading"
        data-testid={StaffTestIds.SUPPORT_FORM}
      >
        <h3 id="support-form-heading" className="text-lg font-semibold text-fg">
          {copy.form.heading}
        </h3>
        <FormField
          id="support-operator-email"
          label={copy.form.operatorEmail}
          type="email"
          value={operatorEmail}
          onChange={setOperatorEmail}
          error={errors.operatorEmail}
        />
        <FormField
          id="support-reason"
          label={copy.form.reason}
          value={reason}
          onChange={setReason}
          error={errors.reason}
        />
        <FormField
          id="support-hours"
          label={copy.form.hours}
          type="number"
          inputMode="numeric"
          hint={copy.form.hoursHint}
          value={hours}
          onChange={setHours}
          error={errors.hours}
        />
        {error && (
          <p
            role="alert"
            className="text-sm text-danger-600 dark:text-danger-400"
            data-testid={StaffTestIds.SUPPORT_ERROR}
          >
            {error}
          </p>
        )}
        {notice && <p role="status">{notice}</p>}
        <Button
          type="submit"
          disabled={create.isPending}
          data-testid={StaffTestIds.SUPPORT_SUBMIT}
        >
          {create.isPending ? copy.form.submitting : copy.form.submit}
        </Button>
      </form>
    </section>
  )
}
