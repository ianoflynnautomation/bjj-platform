import { screen, within } from '@testing-library/react'
import { Route, Routes } from 'react-router'
import { http } from 'msw'
import { describe, it, expect } from 'vitest'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { applyBranding } from '@/config/branding'
import {
  CompetitionCardTestIds,
  CompetitionsFeaturedTestIds,
} from '@/constants/competitionDataTestIds'
import {
  COMPETITIONS_API,
  renderCompetitionsPage,
  seedCompetitions,
  seedCompetitionsError,
  seedCompetitionsPending,
} from '@/features/competitions/testing/competitions-test-helpers'
import CompetitionsPage from '@/pages/CompetitionsPage'
import { createCompetitionSummary } from '@/testing/factories/competition.factory'
import { server } from '@/testing/msw/server'
import { renderWithProviders } from '@/testing/render-utils'

const { featured } = uiContent.competition
const ON = { Competitions: true }

function upcoming(): ReturnType<typeof createCompetitionSummary>[] {
  // The API returns them earliest day first (R3); the page keeps that order.
  return [
    createCompetitionSummary({
      name: 'BJJ Éire Spring Open',
      slug: 'spring-open',
      date: '2026-03-14',
      divisionCount: 4,
      entryFeeCents: 3000,
      registrationState: 'OPEN',
    }),
    createCompetitionSummary({
      name: 'BJJ Éire Summer Open',
      slug: 'summer-open',
      date: '2026-06-27',
      divisionCount: 1,
      registrationState: 'NOT_OPEN',
    }),
  ]
}

async function findFeatured(): Promise<HTMLElement> {
  return screen.findByTestId(CompetitionsFeaturedTestIds.FEATURED_SECTION)
}

describe('CompetitionsPage', () => {
  // #3006
  it('given two upcoming BJJ Éire competitions, when a visitor opens Competitions, then the page lists each one earliest first with its day, venue, fee, divisions and registration state', async () => {
    seedCompetitions(upcoming())
    renderCompetitionsPage()

    const section = await findFeatured()
    expect(
      within(section).getByRole('heading', { level: 2, name: featured.heading })
    ).toBeInTheDocument()
    const cards = within(section).getAllByTestId(
      CompetitionsFeaturedTestIds.FEATURED_CARD
    )
    expect(
      cards.map(
        card =>
          within(card).getByTestId(CompetitionCardTestIds.NAME).textContent
      )
    ).toEqual(['BJJ Éire Spring Open', 'BJJ Éire Summer Open'])
    const first = within(cards[0])
    expect(first.getByTestId(CompetitionCardTestIds.DATE)).toHaveTextContent(
      '2026'
    )
    expect(first.getByTestId(CompetitionCardTestIds.VENUE)).toBeInTheDocument()
    expect(first.getByTestId(CompetitionCardTestIds.FEE)).toHaveTextContent(
      '€30.00'
    )
    expect(
      first.getByTestId(CompetitionCardTestIds.DIVISION_COUNT)
    ).toHaveTextContent('4')
    expect(first.getByTestId(CompetitionCardTestIds.STATE)).toBeInTheDocument()
  })

  // #3006 as amended by #9198: no organisation's logo is built in.
  it('given an organisation with no logo, when a visitor opens Competitions, then each card is headed by a neutral decorative placeholder', async () => {
    seedCompetitions(upcoming())
    renderCompetitionsPage()

    const section = await findFeatured()
    const cards = within(section).getAllByTestId(
      CompetitionsFeaturedTestIds.FEATURED_CARD
    )
    for (const card of cards) {
      expect(
        within(card).getByTestId(CompetitionCardTestIds.PLACEHOLDER)
      ).toHaveAttribute('aria-hidden', 'true')
      expect(
        within(card).queryByTestId(CompetitionCardTestIds.IMAGE)
      ).not.toBeInTheDocument()
    }
  })

  it('given an organisation with a logo, when a visitor opens Competitions, then each card is headed by that logo as a decorative image', async () => {
    applyBranding({
      organisationName: 'Test Org',
      logoUrl: 'https://cdn.example.test/logo.png',
      faviconUrl: '',
      contactEmail: '',
    })
    seedCompetitions(upcoming())
    renderCompetitionsPage()

    const section = await findFeatured()
    for (const card of within(section).getAllByTestId(
      CompetitionsFeaturedTestIds.FEATURED_CARD
    )) {
      const image = within(card).getByTestId(CompetitionCardTestIds.IMAGE)
      expect(image).toHaveAttribute('src', 'https://cdn.example.test/logo.png')
      // The heading names the competition, so the logo is hidden from assistive technology.
      expect(image).toHaveAttribute('alt', '')
    }
  })

  // #9006: no list of other organisers' competitions and no search over them.
  // /api/v1/competition is this feature's list (spec 007), so the page does request it.
  it('given upcoming competitions, when a visitor opens Competitions, then there is no directory list and no search', async () => {
    seedCompetitions(upcoming())
    renderCompetitionsPage()

    await findFeatured()
    expect(screen.queryByRole('searchbox')).not.toBeInTheDocument()
  })

  // #9006, #3007: the existing empty state when none is upcoming.
  it('given no upcoming BJJ Éire competition, when a visitor opens Competitions, then the page shows its empty state', async () => {
    seedCompetitions([])
    renderCompetitionsPage()

    expect(
      await screen.findByText(uiContent.competitions.noData.title)
    ).toBeInTheDocument()
    expect(
      screen.queryByTestId(CompetitionsFeaturedTestIds.FEATURED_SECTION)
    ).not.toBeInTheDocument()
  })

  // #9006: a failed request says so and offers a retry, now that nothing else is on the page.
  it('given the BJJ Éire competitions request fails, when a visitor opens Competitions, then an error with a retry is shown', async () => {
    seedCompetitionsError()
    renderCompetitionsPage()

    expect(
      await screen.findByRole('button', { name: /retry/i })
    ).toBeInTheDocument()
  })

  it('given the BJJ Éire competitions request is still loading, when a visitor opens Competitions, then a loading indicator is shown', () => {
    seedCompetitionsPending()
    renderCompetitionsPage()

    expect(screen.getByRole('status')).toBeInTheDocument()
  })

  it('given the page opens, when it renders, then the competitions title is the main heading', async () => {
    seedCompetitions([])
    renderCompetitionsPage()

    expect(
      await screen.findByRole('heading', {
        level: 1,
        name: uiContent.competitions.pageTitle.all,
      })
    ).toBeInTheDocument()
  })

  // #3008: one page of up to 100, whatever page the address names.
  it('given the page opens on any page, then the competitions were fetched as one page of up to 100', async () => {
    const requests: URLSearchParams[] = []
    seedCompetitions(upcoming())
    // Registered last so it sees the request first, then falls through to the seed.
    server.use(
      http.get(COMPETITIONS_API, ({ request }) => {
        requests.push(new URL(request.url).searchParams)
      })
    )
    renderWithProviders(<CompetitionsPage />, {
      initialRoutes: [`${paths.competitions.path}?page=2`],
      featureFlags: ON,
    })

    await findFeatured()
    expect(requests).toHaveLength(1)
    expect(requests[0].get('page')).toBe('1')
    expect(requests[0].get('pageSize')).toBe('100')
  })

  // #3009
  it('given a competition card, when the visitor opens it, then they reach /competitions/{slug}', async () => {
    seedCompetitions(upcoming())
    const { user } = renderWithProviders(
      <Routes>
        <Route path={paths.competitions.path} element={<CompetitionsPage />} />
        <Route
          path={paths.competition.path}
          element={<p>competition page reached</p>}
        />
      </Routes>,
      {
        initialRoutes: [paths.competitions.path],
        featureFlags: ON,
      }
    )

    const section = await findFeatured()
    await user.click(
      within(section).getAllByTestId(CompetitionCardTestIds.LINK)[0]
    )

    expect(
      await screen.findByText('competition page reached')
    ).toBeInTheDocument()
  })
})
