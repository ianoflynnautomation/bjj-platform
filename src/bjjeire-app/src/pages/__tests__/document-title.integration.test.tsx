import { waitFor } from '@testing-library/react'
import { describe, it, expect } from 'vitest'
import AboutPage from '@/pages/AboutPage'
import DirectoryClosedPage from '@/pages/DirectoryClosedPage'
import { renderWithProviders } from '@/testing/render-utils'
import {
  renderCompetitionsPage,
  seedBjjEireCompetitions,
} from '@/features/bjjeire-competitions/testing/bjjeire-competitions-test-helpers'
import {
  renderShopPage,
  seedProducts,
} from '@/features/merch/testing/merch-test-helpers'

const PAGES: [string, () => void, string][] = [
  [
    'Competitions',
    (): void => {
      seedBjjEireCompetitions([])
      renderCompetitionsPage()
    },
    'BJJ Competitions | BJJ Éire',
  ],
  [
    'Shop',
    (): void => {
      seedProducts([])
      renderShopPage()
    },
    'Shop | BJJ Éire',
  ],
  [
    'About',
    (): void => {
      renderWithProviders(<AboutPage />)
    },
    'About | BJJ Éire',
  ],
  [
    'Directory closed',
    (): void => {
      renderWithProviders(<DirectoryClosedPage />)
    },
    'Directory closed | BJJ Éire',
  ],
]

describe('Document title', () => {
  it.each(PAGES)(
    'given the %s page, when it opens, then the tab title names the page',
    async (_name, renderPage, title) => {
      renderPage()

      await waitFor(() => {
        expect(document.title).toBe(title)
      })
    }
  )
})
