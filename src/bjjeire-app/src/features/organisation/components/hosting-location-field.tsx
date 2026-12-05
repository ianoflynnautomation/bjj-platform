import type { JSX } from 'react'
import { SelectField } from '@/components/ui/form/select-field'
import { uiContent } from '@/config/ui-content'
import type { LocationDto } from '@/types/organisation'

const { closedSuffix } = uiContent.organisation

interface HostingLocationFieldProps {
  id: string
  label: string
  placeholder: string
  locations: readonly LocationDto[]
  value: string
  onChange: (value: string) => void
  error?: string
  dataTestId: string
}

/** The location a competition or a product is sold from (#9113). */
export const HostingLocationField = function HostingLocationField({
  id,
  label,
  placeholder,
  locations,
  value,
  onChange,
  error,
  dataTestId,
}: HostingLocationFieldProps): JSX.Element {
  return (
    <SelectField
      id={id}
      label={label}
      value={value}
      onChange={onChange}
      placeholder={placeholder}
      error={error}
      dataTestId={dataTestId}
      options={locations.map(location => ({
        value: location.id,
        label:
          location.state === 'CLOSED'
            ? `${location.name} (${closedSuffix})`
            : location.name,
      }))}
    />
  )
}
