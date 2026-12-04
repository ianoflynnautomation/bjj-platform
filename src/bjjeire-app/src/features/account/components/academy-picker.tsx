import type { JSX } from 'react'
import { uiContent } from '@/config/ui-content'
import { AccountProfileTestIds } from '@/constants/accountDataTestIds'
import { AcademyNameField } from '@/features/bjjeire-competitions/components/academy-name-field'
import type { AcademyMode, ProfileFormErrors } from '../utils/profile-form'

const { form } = uiContent.account

interface AcademyPickerProps {
  mode: AcademyMode
  name: string
  errors: ProfileFormErrors
  onModeChange: (mode: AcademyMode) => void
  onNameChange: (name: string) => void
}

const MODES: readonly { mode: AcademyMode; label: string }[] = [
  { mode: 'typed', label: form.academyTyped },
  { mode: 'none', label: form.academyNone },
]

/**
 * The competitor's academy (#9013, amending #5008): a name they type, with
 * names other competitors already used offered as suggestions, or no academy.
 */
export const AcademyPicker = function AcademyPicker({
  mode,
  name,
  errors,
  onModeChange,
  onNameChange,
}: AcademyPickerProps): JSX.Element {
  return (
    <fieldset className="space-y-3">
      <legend className="text-sm font-semibold text-fg-muted">
        {form.academy}
      </legend>
      <div className="flex flex-col gap-1 sm:flex-row sm:flex-wrap sm:gap-x-5">
        {MODES.map(option => (
          <label
            key={option.mode}
            className="flex min-h-11 items-center gap-2 text-sm text-fg"
          >
            <input
              type="radio"
              name="academy-mode"
              className="h-4 w-4 accent-primary-600"
              checked={mode === option.mode}
              onChange={() => onModeChange(option.mode)}
            />
            {option.label}
          </label>
        ))}
      </div>

      {mode === 'typed' && (
        <AcademyNameField
          id="competitor-academy-name"
          label={form.academyName}
          value={name}
          onChange={onNameChange}
          error={errors.academyName}
          hint={form.academyNameHint}
          suggestionsLabel={form.academySuggestions}
          suggestionsTestId={AccountProfileTestIds.ACADEMY_SUGGESTIONS}
          optionTestId={AccountProfileTestIds.ACADEMY_OPTION}
        />
      )}
    </fieldset>
  )
}
