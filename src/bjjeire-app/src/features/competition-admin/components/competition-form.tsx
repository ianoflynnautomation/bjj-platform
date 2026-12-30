import { useState, type JSX, type ReactNode, type SyntheticEvent } from 'react'
import { Button } from '@/components/ui/button/button'
import { uiContent } from '@/config/ui-content'
import { CompetitionAdminTestIds } from '@/constants/competitionDataTestIds'
import type {
  DivisionDto,
  CompetitionCommand,
  CompetitionVenueDto,
} from '@/types/competitions'
import { addDivisions } from '../utils/division-generator'
import {
  toCommand,
  validateCompetitionForm,
  type CompetitionFormErrors,
  type CompetitionFormValues,
} from '../utils/competition-form'
import { DivisionGenerator } from './division-generator'
import { DivisionTable } from './division-table'
import { FormField } from '@/components/ui/form/form-field'
import { HostingLocationTestIds } from '@/constants/organisationDataTestIds'
import { HostingLocationField } from '@/features/organisation/components/hosting-location-field'
import { useLocations } from '@/features/organisation/hooks/useLocations'
import {
  chosenLocationId,
  currencyFor,
  zoneFor,
} from '@/features/organisation/utils/hosting-location'
import { registrationZoneLabel } from '@/features/competitions/utils/competition-format'

const { form, divisions: divisionCopy } = uiContent.competitionAdmin

interface CompetitionFormProps {
  initialValues: CompetitionFormValues
  initialDivisions: readonly DivisionDto[]
  existingVenue?: CompetitionVenueDto | null
  /** The saved competition's currency, for a closed one, or when its location is not loaded. */
  existingCurrency?: string
  readOnly?: boolean
  submitLabel: string
  savingLabel: string
  isSaving: boolean
  onSubmit: (command: CompetitionCommand) => void
  /** Told on the first change, so the page can hold back Publish until the change is saved. */
  onDirty?: () => void
  error?: string | null
  notice?: string | null
  /** Rendered beside the submit button, for Publish. */
  actions?: ReactNode
}

export const CompetitionForm = function CompetitionForm({
  initialValues,
  initialDivisions,
  existingVenue,
  existingCurrency,
  readOnly = false,
  submitLabel,
  savingLabel,
  isSaving,
  onSubmit,
  onDirty,
  error,
  notice,
  actions,
}: CompetitionFormProps): JSX.Element {
  const [values, setValues] = useState(initialValues)
  const [divisions, setDivisions] = useState<DivisionDto[]>([
    ...initialDivisions,
  ])
  const [errors, setErrors] = useState<CompetitionFormErrors>({})
  const [submitted, setSubmitted] = useState(false)
  const locations = useLocations().data?.data ?? []
  const locationId = chosenLocationId(values.locationId, locations)
  const zone = zoneFor(locationId, locations)
  // Saving takes the location's currency. A closed record keeps the one it was charged in.
  const currency =
    readOnly && existingCurrency
      ? existingCurrency
      : currencyFor(locationId, locations, existingCurrency)
  const zoneLabel = registrationZoneLabel(zone)
  const irish = zoneLabel === uiContent.competition.details.timeZoneNote

  function ready(next: CompetitionFormValues): CompetitionFormValues {
    return {
      ...next,
      locationId: chosenLocationId(next.locationId, locations),
    }
  }

  function changed(): void {
    onDirty?.()
  }

  function setField(field: keyof CompetitionFormValues, value: string): void {
    const next = { ...values, [field]: value }
    setValues(next)
    if (submitted) {
      const resolved = ready(next)
      setErrors(
        validateCompetitionForm(
          resolved,
          zoneFor(resolved.locationId, locations)
        )
      )
    }
    changed()
  }

  function handleSubmit(event: SyntheticEvent<HTMLFormElement>): void {
    event.preventDefault()
    setSubmitted(true)
    const resolved = ready(values)
    const found = validateCompetitionForm(
      resolved,
      zoneFor(resolved.locationId, locations)
    )
    setErrors(found)
    if (Object.keys(found).length === 0) {
      onSubmit(
        toCommand(
          resolved,
          divisions,
          existingVenue,
          zoneFor(resolved.locationId, locations)
        )
      )
    }
  }

  const field = (
    name: keyof CompetitionFormValues,
    label: string,
    extra: Partial<Parameters<typeof FormField>[0]> = {}
  ): JSX.Element => (
    <FormField
      id={`competition-${name}`}
      label={label}
      value={values[name]}
      onChange={value => setField(name, value)}
      error={errors[name]}
      {...extra}
    />
  )

  return (
    <form
      noValidate
      onSubmit={handleSubmit}
      className="space-y-8"
      data-testid={CompetitionAdminTestIds.FORM}
    >
      <fieldset disabled={readOnly || isSaving} className="min-w-0 space-y-8">
        <section
          aria-labelledby="competition-details-heading"
          className="space-y-4"
        >
          <h2
            id="competition-details-heading"
            className="text-lg font-bold text-fg"
          >
            {form.detailsHeading}
          </h2>
          <div className="grid gap-4 md:grid-cols-2">
            <HostingLocationField
              id="competition-locationId"
              label={form.location}
              placeholder={form.locationPlaceholder}
              locations={locations}
              value={locationId}
              onChange={value => setField('locationId', value)}
              error={errors.locationId}
              dataTestId={HostingLocationTestIds.COMPETITION}
            />
            {field('name', form.name)}
            {field('slug', form.slug, { hint: form.slugHint })}
            {field('date', form.date, { type: 'date' })}
            {field(
              'entryFee',
              currency === 'EUR'
                ? form.entryFee
                : form.entryFeeInCurrency.replace('{currency}', currency),
              { inputMode: 'decimal' }
            )}
            {field('venueName', form.venueName)}
            {field('venueAddress', form.venueAddress)}
            {field(
              'opensAt',
              irish
                ? form.opensAt
                : form.opensAtInZone.replace('{zone}', zoneLabel),
              { type: 'datetime-local' }
            )}
            {field(
              'closesAt',
              irish
                ? form.closesAt
                : form.closesAtInZone.replace('{zone}', zoneLabel),
              { type: 'datetime-local' }
            )}
            {field('competitorLimit', form.competitorLimit, {
              inputMode: 'numeric',
              hint: form.competitorLimitHint,
            })}
          </div>
          {field('description', form.description, { multiline: true })}
        </section>

        <section
          aria-labelledby="competition-divisions-heading"
          className="space-y-4"
        >
          <h2
            id="competition-divisions-heading"
            className="text-lg font-bold text-fg"
          >
            {divisionCopy.heading}
          </h2>
          {!readOnly && (
            <DivisionGenerator
              onAdd={generated => {
                setDivisions(current => addDivisions(current, generated))
                changed()
              }}
            />
          )}
          <DivisionTable
            divisions={divisions}
            readOnly={readOnly}
            onRemove={index => {
              setDivisions(current => current.filter((_, i) => i !== index))
              changed()
            }}
          />
        </section>
      </fieldset>

      {error && (
        <p
          role="alert"
          className="rounded-lg border border-danger-500/25 bg-danger-50 p-3 text-sm text-danger-700 dark:bg-danger-950/50 dark:text-danger-300"
          data-testid={CompetitionAdminTestIds.FORM_ERROR}
        >
          {error}
        </p>
      )}
      {notice && (
        <p
          role="status"
          className="rounded-lg bg-accent-subtle p-3 text-sm text-accent ring-1 ring-accent/20"
          data-testid={CompetitionAdminTestIds.FORM_NOTICE}
        >
          {notice}
        </p>
      )}

      {!readOnly && (
        <div className="flex flex-wrap items-start gap-3">
          <Button
            type="submit"
            disabled={isSaving}
            data-testid={CompetitionAdminTestIds.SUBMIT}
          >
            {isSaving ? savingLabel : submitLabel}
          </Button>
          {actions}
        </div>
      )}
    </form>
  )
}
