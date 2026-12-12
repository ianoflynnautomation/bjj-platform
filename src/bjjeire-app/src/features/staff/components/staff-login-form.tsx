import { useState, type JSX, type SyntheticEvent } from 'react'
import { Button } from '@/components/ui/button/button'
import { FormField } from '@/components/ui/form/form-field'
import { SelectField } from '@/components/ui/form/select-field'
import { uiContent } from '@/config/ui-content'
import { StaffTestIds } from '@/constants/staffDataTestIds'
import type { LocationDto } from '@/types/organisation'
import type {
  InviteStaffCommand,
  StaffLoginDto,
  StaffRole,
} from '@/types/staff'

const copy = uiContent.staff.admin
const roleNames = uiContent.staff.roles
const ROLES: readonly StaffRole[] = ['OWNER', 'MANAGER', 'COACH', 'FRONT_DESK']

interface StaffLoginFormProps {
  /** The login being edited, or null to invite someone. */
  editing: StaffLoginDto | null
  locations: readonly LocationDto[]
  isSaving: boolean
  error: string | null
  onInvite: (command: InviteStaffCommand) => void
  onUpdate: (command: Omit<InviteStaffCommand, 'email'>) => void
  onCancelEdit: () => void
}

interface Errors {
  email?: string
  displayName?: string
  role?: string
  locations?: string
}

/** Invite a staff member, or change one's name, role and locations (#9101, #9105). */
export const StaffLoginForm = function StaffLoginForm({
  editing,
  locations,
  isSaving,
  error,
  onInvite,
  onUpdate,
  onCancelEdit,
}: StaffLoginFormProps): JSX.Element {
  const [email, setEmail] = useState(editing?.email ?? '')
  const [displayName, setDisplayName] = useState(editing?.displayName ?? '')
  const [role, setRole] = useState<StaffRole | ''>(editing?.role ?? '')
  const [locationIds, setLocationIds] = useState<string[]>(
    editing?.locationIds ?? []
  )
  const [errors, setErrors] = useState<Errors>({})
  // Closed locations stay listed while a login still names one, so saving does not drop it silently.
  const choices = locations.filter(
    location => location.state === 'OPEN' || locationIds.includes(location.id)
  )

  function validate(): Errors {
    const found: Errors = {}
    if (editing === null && !/^[^\s@]+@[^\s@]+$/u.test(email.trim())) {
      found.email = copy.validation.email
    }
    const name = displayName.trim()
    if (name === '' || name.length > 80) {
      found.displayName = copy.validation.displayName
    }
    if (role === '') {
      found.role = copy.validation.role
    } else if (role !== 'OWNER' && locationIds.length === 0) {
      found.locations = copy.validation.locations
    }
    return found
  }

  function handleSubmit(event: SyntheticEvent<HTMLFormElement>): void {
    event.preventDefault()
    const found = validate()
    setErrors(found)
    if (Object.keys(found).length > 0 || role === '') {
      return
    }
    const command = {
      displayName: displayName.trim(),
      role,
      locationIds: role === 'OWNER' ? [] : locationIds,
    }
    if (editing === null) {
      onInvite({ ...command, email: email.trim() })
    } else {
      onUpdate(command)
    }
  }

  function toggle(id: string): void {
    setLocationIds(current =>
      current.includes(id)
        ? current.filter(existing => existing !== id)
        : [...current, id]
    )
  }

  let submitLabel: string
  if (editing === null) {
    submitLabel = isSaving ? copy.form.inviting : copy.form.invite
  } else {
    submitLabel = isSaving ? copy.form.saving : copy.form.save
  }

  return (
    <form
      noValidate
      onSubmit={handleSubmit}
      className="max-w-xl space-y-4"
      aria-labelledby="staff-form-heading"
      data-testid={StaffTestIds.FORM}
    >
      <h2 id="staff-form-heading" className="text-xl font-bold text-fg">
        {editing === null ? copy.form.inviteHeading : copy.form.editHeading}
      </h2>
      <FormField
        id="staff-email"
        label={copy.form.email}
        type="email"
        value={email}
        onChange={setEmail}
        readOnly={editing !== null}
        error={errors.email}
      />
      <FormField
        id="staff-display-name"
        label={copy.form.displayName}
        value={displayName}
        onChange={setDisplayName}
        error={errors.displayName}
      />
      <SelectField
        id="staff-role"
        label={copy.form.role}
        value={role}
        onChange={value => setRole(value as StaffRole | '')}
        options={ROLES.map(value => ({ value, label: roleNames[value] }))}
        placeholder={copy.form.rolePlaceholder}
        error={errors.role}
        dataTestId={StaffTestIds.ROLE}
      />
      {role !== '' && role !== 'OWNER' && (
        <fieldset className="space-y-2" aria-describedby="staff-locations-hint">
          <legend className="text-sm font-semibold text-fg-muted">
            {copy.form.locations}
          </legend>
          <p id="staff-locations-hint" className="text-sm text-fg-subtle">
            {copy.form.locationsHint}
          </p>
          {choices.map(location => (
            <label
              key={location.id}
              className="flex items-center gap-2 text-sm text-fg"
            >
              <input
                type="checkbox"
                checked={locationIds.includes(location.id)}
                onChange={() => toggle(location.id)}
              />
              {location.name}
            </label>
          ))}
          {errors.locations && (
            <p
              role="alert"
              className="text-sm text-danger-600 dark:text-danger-400"
            >
              {errors.locations}
            </p>
          )}
        </fieldset>
      )}
      {error && (
        <p
          role="alert"
          className="text-sm text-danger-600 dark:text-danger-400"
          data-testid={StaffTestIds.FORM_ERROR}
        >
          {error}
        </p>
      )}
      <div className="flex gap-3">
        <Button
          type="submit"
          disabled={isSaving}
          data-testid={StaffTestIds.SUBMIT}
        >
          {submitLabel}
        </Button>
        {editing !== null && (
          <Button type="button" variant="outline" onClick={onCancelEdit}>
            {copy.form.cancel}
          </Button>
        )}
      </div>
    </form>
  )
}
