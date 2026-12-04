import { useState, type JSX } from 'react'
import { FormField } from '@/components/ui/form/form-field'
import { useAcademySuggestions } from '../hooks/useAcademySuggestions'

interface AcademyNameFieldProps {
  id: string
  label: string
  value: string
  onChange: (value: string) => void
  error?: string
  hint?: string
  suggestionsLabel: string
  suggestionsTestId: string
  optionTestId: string
}

/**
 * A typed academy name with names other competitors already used offered as
 * the person types (spec 006, #9013). A suggestion only fills the field: the
 * person's own text is kept if they pick none.
 */
export const AcademyNameField = function AcademyNameField({
  id,
  label,
  value,
  onChange,
  error,
  hint,
  suggestionsLabel,
  suggestionsTestId,
  optionTestId,
}: AcademyNameFieldProps): JSX.Element {
  const [picked, setPicked] = useState<string | null>(null)
  const suggestions = useAcademySuggestions(value).filter(
    name => name !== value
  )
  const offered = picked === value ? [] : suggestions

  return (
    <div className="space-y-2">
      <FormField
        id={id}
        label={label}
        value={value}
        onChange={onChange}
        error={error}
        hint={hint}
      />
      {offered.length > 0 && (
        <ul
          aria-label={suggestionsLabel}
          className="divide-y divide-hairline rounded-lg ring-1 ring-hairline"
          data-testid={suggestionsTestId}
        >
          {offered.map(name => (
            <li key={name}>
              <button
                type="button"
                className="flex min-h-11 w-full items-center px-3 text-left text-sm text-fg hover:bg-muted focus:outline-none focus-visible:ring-2 focus-visible:ring-ring-focus"
                onClick={() => {
                  setPicked(name)
                  onChange(name)
                }}
                data-testid={optionTestId}
              >
                {name}
              </button>
            </li>
          ))}
        </ul>
      )}
    </div>
  )
}
