import { screen, waitFor } from '@testing-library/react'
import { afterEach, describe, expect, it } from 'vitest'
import Footer from '@/components/layout/footer'
import Navigation from '@/components/layout/navigation'
import { applyBranding, resetBranding } from '@/config/branding'
import { FooterTestIds, NavigationTestIds } from '@/constants/commonDataTestIds'
import { seedCompetitions } from '@/features/competitions/testing/competitions-test-helpers'
import CompetitionsPage from '@/pages/CompetitionsPage'
import { renderWithProviders } from '@/testing/render-utils'

const northside = {
  organisationName: 'Northside Grappling',
  logoUrl: 'https://cdn.example/logo.png',
  faviconUrl: '',
  contactEmail: 'hello@northside.example',
}

function renderBranded(): void {
  seedCompetitions([])
  renderWithProviders(
    <>
      <Navigation />
      <CompetitionsPage />
      <Footer />
    </>,
    { featureFlags: { Competitions: true, Merch: true } }
  )
}

afterEach(() => {
  resetBranding()
})

describe('organisation branding', () => {
  // #9141
  it('given a logo and a contact email, when the page opens, then the header, title and footer use them', async () => {
    applyBranding(northside)
    renderBranded()

    const logo = screen.getByTestId(NavigationTestIds.LOGO_LINK)
    expect(logo.querySelector('img')).toHaveAttribute(
      'alt',
      'Northside Grappling'
    )
    expect(logo).not.toHaveTextContent('Northside Grappling')
    await waitFor(() =>
      expect(document.title).toBe('BJJ Competitions | Northside Grappling')
    )
    expect(screen.getByTestId(FooterTestIds.CONTACT)).toHaveAttribute(
      'href',
      'mailto:hello@northside.example'
    )
    expect(screen.getByTestId(FooterTestIds.CONTACT)).toHaveTextContent(
      'hello@northside.example'
    )
  })

  it('given no logo, when the page opens, then the header shows the organisation name as text', () => {
    applyBranding({ ...northside, logoUrl: '' })
    renderBranded()

    const logo = screen.getByTestId(NavigationTestIds.LOGO_LINK)
    expect(logo).toHaveTextContent('Northside Grappling')
    expect(logo.querySelector('img')).toBeNull()
  })
})
