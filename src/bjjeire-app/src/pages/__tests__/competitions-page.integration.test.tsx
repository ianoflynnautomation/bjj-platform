import { screen, within } from '@testing-library/react'
import { Route, Routes } from 'react-router'
import { http } from 'msw'
import { describe, it, expect, vi } from 'vitest'
import { API_BASE_PATH } from '@/config/api-routes'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { BJJEIRE_COMPETITION_IMAGE } from '@/features/bjjeire-competitions/utils/card-image'
import {
  BjjEireCompetitionCardTestIds,
  BjjEireCompetitionsFeaturedTestIds,
} from '@/constants/bjjEireCompetitionDataTestIds'
import {
  BJJEIRE_COMPETITIONS_API,
  renderCompetitionsPage,
  seedBjjEireCompetitions,
  seedBjjEireCompetitionsError,
  seedBjjEireCompetitionsPending,
} from '@/features/bjjeire-competitions/testing/bjjeire-competitions-test-helpers'
import CompetitionsPage from '@/pages/CompetitionsPage'
import { createBjjEireCompetitionSummary } from '@/testing/factories/bjjeire-competition.factory'
import { server } from '@/testing/msw/server'
import { renderWithProviders } from '@/testing/render-utils'
import { testApiUrl } from '@/testing/seed-helpers'

const { featured } = uiContent.bjjEireCompetitions
const ON = { BjjEireCompetitions: true }
const RETIRED_DIRECTORY_ROUTE = `${API_BASE_PATH}/competition`

function upcoming(): ReturnType<typeof createBjjEireCompetitionSummary>[] {
  // The API returns them earliest day first (R3); the page keeps that order.
  return [
    createBjjEireCompetitionSummary({
      name: 'BJJ Éire Spring Open',
      slug: 'spring-open',
      date: '2026-03-14',
      divisionCount: 4,
      entryFeeCents: 3000,
      registrationState: 'OPEN',
    }),
    createBjjEireCompetitionSummary({
      name: 'BJJ Éire Summer Open',
      slug: 'summer-open',
      date: '2026-06-27',
      divisionCount: 1,
      registrationState: 'NOT_OPEN',
    }),
  ]
}

async function findFeatured(): Promise<HTMLElement> {
  return screen.findByTestId(
    BjjEireCompetitionsFeaturedTestIds.FEATURED_SECTION
  )
}

describe('CompetitionsPage', () => {
  // #3006
  it('given two upcoming BJJ Éire competitions, when a visitor opens Competitions, then the page lists each one earliest first with its day, venue, fee, divisions and registration state', async () => {
    seedBjjEireCompetitions(upcoming())
    renderCompetitionsPage()

    const section = await findFeatured()
    expect(
      within(section).getByRole('heading', { level: 2, name: featured.heading })
    ).toBeInTheDocument()
    const cards = within(section).getAllByTestId(
      BjjEireCompetitionsFeaturedTestIds.FEATURED_CARD
    )
    expect(
      cards.map(
        card =>
          within(card).getByTestId(BjjEireCompetitionCardTestIds.NAME)
            .textContent
      )
    ).toEqual(['BJJ Éire Spring Open', 'BJJ Éire Summer Open'])
    const first = within(cards[0])
    expect(
      first.getByTestId(BjjEireCompetitionCardTestIds.DATE)
    ).toHaveTextContent('2026')
    expect(
      first.getByTestId(BjjEireCompetitionCardTestIds.VENUE)
    ).toBeInTheDocument()
    expect(
      first.getByTestId(BjjEireCompetitionCardTestIds.FEE)
    ).toHaveTextContent('€30.00')
    expect(
      first.getByTestId(BjjEireCompetitionCardTestIds.DIVISION_COUNT)
    ).toHaveTextContent('4')
    expect(
      first.getByTestId(BjjEireCompetitionCardTestIds.STATE)
    ).toBeInTheDocument()
  })

  // #3006
  it('given an upcoming BJJ Éire competition, when a visitor opens Competitions, then its featured card shows the BJJ Éire logo as a decorative header image', async () => {
    seedBjjEireCompetitions(upcoming())
    renderCompetitionsPage()

    const section = await findFeatured()
    const cards = within(section).getAllByTestId(
      BjjEireCompetitionsFeaturedTestIds.FEATURED_CARD
    )
    for (const card of cards) {
      const image = within(card).getByTestId(
        BjjEireCompetitionCardTestIds.IMAGE
      )
      expect(image).toHaveAttribute('src', BJJEIRE_COMPETITION_IMAGE)
      // The same logo on every card: the heading names the competition, so
      // the image is hidden from assistive technology.
      expect(image).toHaveAttribute('alt', '')
      expect(image).toHaveAttribute('loading', 'lazy')
    }
  })

  // #9006: no list of other organisers' competitions and no search over them.
  it('given upcoming BJJ Éire competitions, when a visitor opens Competitions, then there is no directory list, no search and no directory request', async () => {
    const directoryRequested = vi.fn()
    server.use(
      // The retired competition directory's route, which no longer has an API_ROUTES entry (spec 006).
      http.get(testApiUrl(RETIRED_DIRECTORY_ROUTE), () => {
        directoryRequested()
      })
    )
    seedBjjEireCompetitions(upcoming())
    renderCompetitionsPage()

    await findFeatured()
    expect(screen.queryByRole('searchbox')).not.toBeInTheDocument()
    expect(directoryRequested).not.toHaveBeenCalled()
  })

  // #9006, #3007: the existing empty state when none is upcoming.
  it('given no upcoming BJJ Éire competition, when a visitor opens Competitions, then the page shows its empty state', async () => {
    seedBjjEireCompetitions([])
    renderCompetitionsPage()

    expect(
      await screen.findByText(uiContent.competitions.noData.title)
    ).toBeInTheDocument()
    expect(
      screen.queryByTestId(BjjEireCompetitionsFeaturedTestIds.FEATURED_SECTION)
    ).not.toBeInTheDocument()
  })

  // #9006: a failed request says so and offers a retry, now that nothing else is on the page.
  it('given the BJJ Éire competitions request fails, when a visitor opens Competitions, then an error with a retry is shown', async () => {
    seedBjjEireCompetitionsError()
    renderCompetitionsPage()

    expect(
      await screen.findByRole('button', { name: /retry/i })
    ).toBeInTheDocument()
  })

  it('given the BJJ Éire competitions request is still loading, when a visitor opens Competitions, then a loading indicator is shown', () => {
    seedBjjEireCompetitionsPending()
    renderCompetitionsPage()

    expect(screen.getByRole('status')).toBeInTheDocument()
  })

  it('given the page opens, when it renders, then the competitions title is the main heading', async () => {
    seedBjjEireCompetitions([])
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
    seedBjjEireCompetitions(upcoming())
    // Registered last so it sees the request first, then falls through to the seed.
    server.use(
      http.get(BJJEIRE_COMPETITIONS_API, ({ request }) => {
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
    seedBjjEireCompetitions(upcoming())
    const { user } = renderWithProviders(
      <Routes>
        <Route path={paths.competitions.path} element={<CompetitionsPage />} />
        <Route
          path={paths.bjjEireCompetition.path}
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
      within(section).getAllByTestId(BjjEireCompetitionCardTestIds.LINK)[0]
    )

    expect(
      await screen.findByText('competition page reached')
    ).toBeInTheDocument()
  })
})
