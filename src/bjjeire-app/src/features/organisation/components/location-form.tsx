import { useState, type JSX, type SyntheticEvent } from 'react'
import { Button } from '@/components/ui/button/button'
import { FormField } from '@/components/ui/form/form-field'
import { uiContent } from '@/config/ui-content'
import { OrganisationTestIds } from '@/constants/organisationDataTestIds'
import type {
  CreateLocationCommand,
  UpdateLocationCommand,
} from '@/types/organisation'
import {
  toCreateLocationCommand,
  toUpdateLocationCommand,
  validateLocationForm,
  type LocationFormErrors,
  type LocationFormValues,
} from '../utils/location-form'

const { form, add, change } = uiContent.organisation

type FieldName = keyof LocationFormValues

interface LocationFormProps {
  initialValues: LocationFormValues
  /** Set while an existing location is being edited. */
  version?: number | null
  isSaving: boolean
  error?: string | null
  /** Fields the API refused, shown until the owner edits them. */
  refused?: LocationFormErrors
  onCreate: (command: CreateLocationCommand) => void
  onUpdate: (command: UpdateLocationCommand) => void
  onCancelEdit?: () => void
}

export const LocationForm = function LocationForm({
  initialValues,
  version = null,
  isSaving,
  error,
  refused = {},
  onCreate,
  onUpdate,
  onCancelEdit,
}: LocationFormProps): JSX.Element {
  const [values, setValues] = useState(initialValues)
  const [errors, setErrors] = useState<LocationFormErrors>({})
  const [submitted, setSubmitted] = useState(false)
  const [editedSince, setEditedSince] = useState<FieldName[]>([])
  const editing = version !== null
  const copy = editing ? change : add

  function update(name: FieldName, value: string): void {
    const next = { ...values, [name]: value }
    setValues(next)
    setEditedSince(current => [...current, name])
    if (submitted) {
      setErrors(validateLocationForm(next))
    }
  }

  function handleSubmit(event: SyntheticEvent<HTMLFormElement>): void {
    event.preventDefault()
    setSubmitted(true)
    const found = validateLocationForm(values)
    setErrors(found)
    if (Object.keys(found).length > 0) {
      return
    }
    setEditedSince([])
    if (version === null) {
      onCreate(toCreateLocationCommand(values))
      return
    }
    onUpdate(toUpdateLocationCommand(values, version))
  }

  const field = (
    name: FieldName,
    label: string,
    extra: Partial<Parameters<typeof FormField>[0]> = {}
  ): JSX.Element => (
    <FormField
      id={`location-${name}`}
      label={label}
      value={values[name]}
      onChange={value => update(name, value)}
      error={
        errors[name] ?? (editedSince.includes(name) ? undefined : refused[name])
      }
      {...extra}
    />
  )

  return (
    <form
      noValidate
      onSubmit={handleSubmit}
      className="space-y-4"
      data-testid={OrganisationTestIds.FORM}
    >
      <h2 className="text-xl font-bold text-fg">{copy.heading}</h2>
      <fieldset disabled={isSaving} className="grid gap-4 md:grid-cols-2">
        {field('name', form.name)}
        {field('street', form.street)}
        {field('postcode', form.postcode)}
        {field('city', form.city)}
        {field('region', form.region, { hint: form.regionHint })}
        {field('country', form.country, { hint: form.countryHint })}
        {field('timeZone', form.timeZone, { hint: form.timeZoneHint })}
        {field('currency', form.currency, { hint: form.currencyHint })}
      </fieldset>
      {error && (
        <p
          role="alert"
          className="text-sm text-danger-600 dark:text-danger-400"
        >
          {error}
        </p>
      )}
      <div className="flex flex-wrap gap-3">
        <Button
          type="submit"
          disabled={isSaving}
          data-testid={OrganisationTestIds.SUBMIT}
        >
          {isSaving ? copy.saving : copy.submit}
        </Button>
        {editing && onCancelEdit && (
          <Button type="button" variant="outline" onClick={onCancelEdit}>
            {change.cancel}
          </Button>
        )}
      </div>
    </form>
  )
}
