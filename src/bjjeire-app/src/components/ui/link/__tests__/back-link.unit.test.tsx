import { screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { BackLink } from '@/components/ui/link/back-link'
import { renderWithProviders } from '@/testing/render-utils'

// #9199: every back link looks and reads the same: a decorative arrow, then "Back to …".
describe('BackLink', () => {
  it('given a destination, when it renders, then it is a link named by its label alone with a decorative arrow', () => {
    renderWithProviders(<BackLink to="/shop" label="Back to Shop" />)

    const link = screen.getByRole('link', { name: 'Back to Shop' })
    expect(link).toHaveAttribute('href', '/shop')
    expect(link.querySelector('svg')).toHaveAttribute('aria-hidden', 'true')
    expect(link.textContent).toBe('Back to Shop')
    expect(link.className).toMatch(/focus-visible:ring-2/)
  })
})
