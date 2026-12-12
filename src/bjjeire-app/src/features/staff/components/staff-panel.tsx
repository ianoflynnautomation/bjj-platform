import { useState, type JSX } from 'react'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { Button } from '@/components/ui/button/button'
import { uiContent } from '@/config/ui-content'
import { StaffTestIds } from '@/constants/staffDataTestIds'
import { useLocations } from '@/features/organisation/hooks/useLocations'
import type { StaffLoginDto } from '@/types/staff'
import {
  inviteStaff,
  reinviteStaff,
  removeStaff,
  updateStaff,
} from '../api/staff-api'
import { STAFF_LOGINS_KEY } from '../api/query-keys'
import { useStaff } from '../hooks/useStaff'
import { useStaffLogins } from '../hooks/useStaffLogins'
import { problemMessage } from '../utils/problem-message'
import { StaffLoginForm } from './staff-login-form'
import { SupportPanel } from './support-panel'

const copy = uiContent.staff.admin
const roleNames = uiContent.staff.roles
const stateNames = uiContent.staff.states

/** The owner's staff page (#9101, #9104, #9105, #9106): logins, then support access. */
export const StaffPanel = function StaffPanel(): JSX.Element {
  const queryClient = useQueryClient()
  const me = useStaff()
  const logins = useStaffLogins()
  const locations = useLocations()
  const [editing, setEditing] = useState<StaffLoginDto | null>(null)
  const [formKey, setFormKey] = useState(0)
  const [error, setError] = useState<string | null>(null)
  const [listError, setListError] = useState<string | null>(null)
  const [notice, setNotice] = useState<string | null>(null)

  const locationNames = new Map(
    (locations.data?.data ?? []).map(location => [location.id, location.name])
  )

  function done(message: string): void {
    void queryClient.invalidateQueries({ queryKey: STAFF_LOGINS_KEY })
    setNotice(message)
    setError(null)
    setListError(null)
    setEditing(null)
    setFormKey(current => current + 1)
  }

  const invite = useMutation({
    mutationFn: inviteStaff,
    onSuccess: () => done(copy.invited),
    onError: failure => setError(problemMessage(failure)),
  })
  const update = useMutation({
    mutationFn: (change: {
      id: string
      command: Parameters<typeof updateStaff>[1]
    }) => updateStaff(change.id, change.command),
    onSuccess: () => done(copy.saved),
    onError: failure => setError(problemMessage(failure)),
  })
  const remove = useMutation({
    mutationFn: removeStaff,
    onSuccess: () => done(copy.removed),
    onError: failure => setListError(problemMessage(failure)),
  })
  const reinvite = useMutation({
    mutationFn: reinviteStaff,
    onSuccess: () => done(copy.reinvited),
    onError: failure => setListError(problemMessage(failure)),
  })

  const rows = logins.data?.data ?? []
  // Support access leaves no standing login behind, so an operator cannot change staff (#9106, FR-006).
  const readOnly = me?.support === true

  function placesOf(login: StaffLoginDto): string {
    if (login.role === 'OWNER') {
      return copy.everyLocation
    }
    return login.locationIds.map(id => locationNames.get(id) ?? id).join(', ')
  }

  return (
    <div className="space-y-10" data-testid={StaffTestIds.ROOT}>
      <div className="space-y-2">
        <h1 className="display-expanded text-3xl font-bold text-fg">
          {copy.heading}
        </h1>
        <p className="text-sm text-fg-subtle">{copy.intro}</p>
        {readOnly && (
          <p role="status" className="text-sm text-fg-muted">
            {copy.supportReadOnly}
          </p>
        )}
      </div>

      {logins.isError && (
        <p
          role="alert"
          className="text-sm text-danger-600 dark:text-danger-400"
          data-testid={StaffTestIds.ERROR}
        >
          {copy.loadFailed}
        </p>
      )}
      {logins.isSuccess && rows.length === 0 && (
        <p className="text-sm text-fg-muted" data-testid={StaffTestIds.EMPTY}>
          {copy.empty}
        </p>
      )}
      {rows.length > 0 && (
        <ul
          aria-label={copy.listLabel}
          className="divide-y divide-hairline rounded-xl bg-surface-solid ring-1 ring-hairline"
          data-testid={StaffTestIds.LIST}
        >
          {rows.map(login => (
            <li
              key={login.id}
              className="flex flex-wrap items-center justify-between gap-3 px-4 py-3"
              data-testid={StaffTestIds.ROW}
            >
              <div>
                <p className="font-semibold text-fg">{login.displayName}</p>
                <p className="text-sm text-fg-muted">
                  {[
                    login.email,
                    roleNames[login.role],
                    placesOf(login),
                    stateNames[login.state],
                    copy.passkeyCount.replace(
                      '{count}',
                      String(login.passkeys.length)
                    ),
                  ].join(' · ')}
                </p>
              </div>
              {!readOnly && (
                <div className="flex flex-wrap gap-2">
                  <Button
                    type="button"
                    variant="outline"
                    size="sm"
                    onClick={() => {
                      setEditing(login)
                      setError(null)
                      setNotice(null)
                      setFormKey(current => current + 1)
                    }}
                    data-testid={StaffTestIds.EDIT}
                  >
                    {copy.edit}
                  </Button>
                  {login.state === 'INVITED' && (
                    <Button
                      type="button"
                      variant="outline"
                      size="sm"
                      disabled={reinvite.isPending}
                      onClick={() => reinvite.mutate(login.id)}
                      data-testid={StaffTestIds.REINVITE}
                    >
                      {copy.reinvite}
                    </Button>
                  )}
                  <Button
                    type="button"
                    variant="outline"
                    size="sm"
                    disabled={remove.isPending}
                    onClick={() => {
                      setNotice(null)
                      remove.mutate(login.id)
                    }}
                    data-testid={StaffTestIds.REMOVE}
                  >
                    {remove.isPending && remove.variables === login.id
                      ? copy.removing
                      : copy.remove}
                  </Button>
                </div>
              )}
            </li>
          ))}
        </ul>
      )}

      {listError && (
        <p
          role="alert"
          className="text-sm text-danger-600 dark:text-danger-400"
          data-testid={StaffTestIds.ERROR}
        >
          {listError}
        </p>
      )}
      {notice && (
        <p role="status" data-testid={StaffTestIds.NOTICE}>
          {notice}
        </p>
      )}

      {!readOnly && (
        <StaffLoginForm
          key={`${editing?.id ?? 'new'}-${formKey}`}
          editing={editing}
          locations={locations.data?.data ?? []}
          isSaving={invite.isPending || update.isPending}
          error={error}
          onInvite={command => {
            setError(null)
            setNotice(null)
            invite.mutate(command)
          }}
          onUpdate={command => {
            if (editing) {
              setError(null)
              setNotice(null)
              update.mutate({
                id: editing.id,
                command: { ...command, version: editing.version },
              })
            }
          }}
          onCancelEdit={() => {
            setEditing(null)
            setError(null)
            setFormKey(current => current + 1)
          }}
        />
      )}

      {/* Support access cannot give or end support access (#9106). */}
      {me !== null && !me.support && <SupportPanel />}
    </div>
  )
}
