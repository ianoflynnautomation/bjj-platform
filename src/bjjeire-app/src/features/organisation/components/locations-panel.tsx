import { useState, type JSX } from 'react'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { Button } from '@/components/ui/button/button'
import { uiContent } from '@/config/ui-content'
import { OrganisationTestIds } from '@/constants/organisationDataTestIds'
import type { LocationDto } from '@/types/organisation'
import {
  closeLocation,
  createLocation,
  updateLocation,
} from '../api/organisation-api'
import { LOCATIONS_KEY } from '../api/query-keys'
import { useLocations } from '../hooks/useLocations'
import {
  emptyLocationForm,
  locationFormFrom,
  type LocationFormErrors,
} from '../utils/location-form'
import { locationFieldErrors, problemMessage } from '../utils/problem-message'
import { LocationForm } from './location-form'
import { useStaff } from '@/features/staff/hooks/useStaff'
import { mayUse } from '@/features/staff/utils/staff-access'

const copy = uiContent.organisation

function placeOf(location: LocationDto): string {
  const { city, country } = location.address
  return `${city}, ${country}`
}

export const LocationsPanel = function LocationsPanel(): JSX.Element {
  const queryClient = useQueryClient()
  const locations = useLocations()
  // A manager views their locations; only an owner adds, edits or closes one (FR-001a).
  const manage = mayUse(useStaff(), 'locationsManage')
  const [editing, setEditing] = useState<LocationDto | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [refused, setRefused] = useState<LocationFormErrors>({})
  const [notice, setNotice] = useState<string | null>(null)
  const [formKey, setFormKey] = useState(0)

  /** A refused field is named beside that field; anything else is one message under the form. */
  function refuse(failure: unknown): void {
    const fields = locationFieldErrors(failure)
    setRefused(fields)
    setError(Object.keys(fields).length > 0 ? null : problemMessage(failure))
  }

  function saved(): void {
    void queryClient.invalidateQueries({ queryKey: LOCATIONS_KEY })
    setEditing(null)
    setError(null)
    setRefused({})
    setFormKey(current => current + 1)
  }

  const create = useMutation({
    mutationFn: createLocation,
    onSuccess: () => {
      setNotice(null)
      saved()
    },
    onError: refuse,
  })
  const update = useMutation({
    mutationFn: (location: {
      id: string
      command: Parameters<typeof updateLocation>[1]
    }) => updateLocation(location.id, location.command),
    onSuccess: () => {
      setNotice(copy.change.saved)
      saved()
    },
    onError: refuse,
  })
  const close = useMutation({
    mutationFn: (location: LocationDto) =>
      closeLocation(location.id, location.version),
    onSuccess: () => {
      setNotice(null)
      saved()
    },
    onError: failure => setError(problemMessage(failure)),
  })

  const rows = locations.data?.data ?? []
  const saving = create.isPending || update.isPending

  return (
    <div className="space-y-8" data-testid={OrganisationTestIds.ROOT}>
      <div className="space-y-2">
        <h1 className="display-expanded text-3xl font-bold text-fg">
          {copy.heading}
        </h1>
        <p className="text-sm text-fg-subtle">{copy.intro}</p>
      </div>

      {locations.isError && (
        <p
          role="alert"
          className="text-sm text-danger-600 dark:text-danger-400"
          data-testid={OrganisationTestIds.ERROR}
        >
          {copy.loadFailed}
        </p>
      )}

      {locations.isSuccess && rows.length === 0 && (
        <p
          className="text-sm text-fg-muted"
          data-testid={OrganisationTestIds.EMPTY}
        >
          {copy.empty}
        </p>
      )}

      {rows.length > 0 && (
        <ul
          aria-label={copy.listLabel}
          className="divide-y divide-hairline rounded-xl bg-surface-solid ring-1 ring-hairline"
          data-testid={OrganisationTestIds.LIST}
        >
          {rows.map(location => (
            <li
              key={location.id}
              className="flex flex-wrap items-center justify-between gap-3 px-4 py-3"
              data-testid={OrganisationTestIds.ROW}
            >
              <div>
                <p className="font-semibold text-fg">{location.name}</p>
                <p className="text-sm text-fg-muted">
                  {`${placeOf(location)} · ${location.timeZone} · ${location.currency} · ${copy.states[location.state]}`}
                </p>
              </div>
              {manage && (
                <div className="flex gap-2">
                  <Button
                    type="button"
                    variant="outline"
                    size="sm"
                    onClick={() => {
                      setEditing(location)
                      setError(null)
                      setRefused({})
                      setNotice(null)
                      setFormKey(current => current + 1)
                    }}
                    data-testid={OrganisationTestIds.EDIT}
                  >
                    {copy.edit}
                  </Button>
                  {location.state === 'OPEN' && (
                    <Button
                      type="button"
                      variant="outline"
                      size="sm"
                      disabled={close.isPending}
                      onClick={() => {
                        setError(null)
                        close.mutate(location)
                      }}
                      data-testid={OrganisationTestIds.CLOSE}
                    >
                      {close.isPending ? copy.closing : copy.close}
                    </Button>
                  )}
                </div>
              )}
            </li>
          ))}
        </ul>
      )}

      {notice && (
        <p role="status" data-testid={OrganisationTestIds.NOTICE}>
          {notice}
        </p>
      )}

      {manage && (
        <LocationForm
          key={`${editing?.id ?? 'new'}-${formKey}`}
          initialValues={
            editing ? locationFormFrom(editing) : emptyLocationForm()
          }
          version={editing?.version ?? null}
          isSaving={saving}
          error={error}
          refused={refused}
          onCreate={command => {
            setError(null)
            setRefused({})
            create.mutate(command)
          }}
          onUpdate={command => {
            if (editing) {
              setError(null)
              setRefused({})
              update.mutate({ id: editing.id, command })
            }
          }}
          onCancelEdit={() => {
            setEditing(null)
            setError(null)
            setRefused({})
            setFormKey(current => current + 1)
          }}
        />
      )}
    </div>
  )
}
