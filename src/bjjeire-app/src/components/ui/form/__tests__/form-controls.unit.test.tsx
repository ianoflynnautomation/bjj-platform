import { render, screen } from '@testing-library/react'
import { describe, it, expect } from 'vitest'
import { FormField } from '../form-field'
import { SelectField } from '../select-field'

const noop = (): void => {}

// #9194: a control's boundary needs 3:1 (WCAG 1.4.11). border-strong is the token measured
// for that in both themes (theme-contrast unit test); the decorative hairline is about 1.2:1.
describe('form controls: a visible boundary', () => {
  it.each([
    ['a text field', false],
    ['a multi-line field', true],
  ])(
    'given %s, when it renders, then its border is the control border, not the hairline',
    (_case, multiline) => {
      render(
        <FormField
          id="name"
          label="Name"
          value=""
          onChange={noop}
          multiline={multiline}
        />
      )

      const field = screen.getByLabelText('Name')

      expect(field).toHaveClass('border-border-strong')
      expect(field).not.toHaveClass('border-hairline')
    }
  )

  it('given a select, when it renders, then its border is the control border, not the hairline', () => {
    render(
      <SelectField
        id="location"
        label="Location"
        value=""
        onChange={noop}
        options={[{ value: 'dublin', label: 'Dublin' }]}
        placeholder="Choose"
      />
    )

    const select = screen.getByLabelText('Location')

    expect(select).toHaveClass('border-border-strong')
    expect(select).not.toHaveClass('border-hairline')
  })

  it('given a field with an error, when it renders, then the error colour replaces the control border', () => {
    render(
      <FormField
        id="email"
        label="Email"
        value=""
        onChange={noop}
        error="Enter your email"
      />
    )

    expect(screen.getByLabelText('Email')).toHaveClass('border-danger-500')
  })
})
