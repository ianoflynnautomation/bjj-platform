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

const { form, divisions: divisionCopy } = uiContent.competitionAdmin

interface CompetitionFormProps {
  initialValues: CompetitionFormValues
  initialDivisions: readonly DivisionDto[]
  existingVenue?: CompetitionVenueDto | null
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

  function changed(): void {
    onDirty?.()
  }

  function setField(field: keyof CompetitionFormValues, value: string): void {
    const next = { ...values, [field]: value }
    setValues(next)
    if (submitted) {
      setErrors(validateCompetitionForm(next))
    }
    changed()
  }

  function handleSubmit(event: SyntheticEvent<HTMLFormElement>): void {
    event.preventDefault()
    setSubmitted(true)
    const found = validateCompetitionForm(values)
    setErrors(found)
    if (Object.keys(found).length === 0) {
      onSubmit(toCommand(values, divisions, existingVenue))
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
      <fieldset disabled={readOnly || isSaving} className="space-y-8">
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
            {field('name', form.name)}
            {field('slug', form.slug, { hint: form.slugHint })}
            {field('date', form.date, { type: 'date' })}
            {field('entryFee', form.entryFee, { inputMode: 'decimal' })}
            {field('venueName', form.venueName)}
            {field('venueAddress', form.venueAddress)}
            {field('opensAt', form.opensAt, { type: 'datetime-local' })}
            {field('closesAt', form.closesAt, { type: 'datetime-local' })}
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
          className="rounded-lg bg-primary-50 p-3 text-sm text-primary-800 ring-1 ring-primary-700/20 dark:bg-primary-950/50 dark:text-primary-200"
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
