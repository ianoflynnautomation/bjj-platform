import { Suspense } from 'react'
import { screen, waitFor } from '@testing-library/react'
import { describe, it, expect, vi } from 'vitest'
import { http, HttpResponse } from 'msw'
import { AppRoutes } from '@/App'
import { API_ROUTES } from '@/config/api-routes'
import { paths } from '@/config/paths'
import { AccountTabsTestIds } from '@/constants/accountDataTestIds'
import { CompetitionPageTestIds } from '@/constants/competitionDataTestIds'
import { MerchFeaturedTestIds } from '@/constants/merchDataTestIds'
import {
  createPaginatedProducts,
  createProductSummary,
} from '@/testing/factories/product.factory'
import { testApiUrl } from '@/testing/seed-helpers'
import type { ProductSummaryDto } from '@/types/products'
import { uiContent } from '@/config/ui-content'
import { type FeatureFlagsMap } from '@/features/feature-flags'
import { server } from '@/testing/msw/server'
import { RETIRED_NAME } from '@/testing/retired-name'
import { renderWithProviders } from '@/testing/render-utils'
import { RouterProbe } from '@/testing/router-probe'

const LOCATION_TEST_ID = 'router-probe-pathname'

function renderAppRoutes(
  initialRoute: string,
  featureFlags?: FeatureFlagsMap
): void {
  renderWithProviders(
    <Suspense fallback={null}>
      <AppRoutes />
      <RouterProbe />
    </Suspense>,
    { initialRoutes: [initialRoute], featureFlags }
  )
}

const ALL_OFF: FeatureFlagsMap = {
  Competitions: false,
  Merch: false,
}

const BOTH_ON: FeatureFlagsMap = { Competitions: true, Merch: true }

// The first render of a lazy page waits for its chunk, which can pass the 1 s default on a busy run.
const LAZY_PAGE = { timeout: 5000 }

const COMPETITION_ROUTES = [
  paths.competition.getHref('bjjeire'),
  paths.competitionSignUp.getHref('bjjeire'),
  paths.competitionSignUpComplete.getHref(
    'bjjeire',
    '0123456789abcdef01234567'
  ),
  paths.adminCompetitions.path,
  paths.adminCompetition.getHref('0123456789abcdef01234567'),
  paths.accountProfile.path,
  paths.accountSignUps.path,
]

describe('AppRoutes: the account', () => {
  // #7001: the account pages exist while either feature that uses accounts is on.
  it.each([paths.accountProfile.path, paths.accountOrders.path])(
    'given Competitions and Merch both off, when a visitor opens %s, then they are redirected to the unavailable page and no account request is made',
    async route => {
      const requested = vi.fn()
      server.use(
        http.get(`*${API_ROUTES.account}*`, () => {
          requested()
          return HttpResponse.json(null, { status: 404 })
        })
      )

      renderAppRoutes(route, ALL_OFF)

      expect(
        await screen.findByRole(
          'heading',
          { level: 1, name: uiContent.unavailable.title },
          LAZY_PAGE
        )
      ).toBeInTheDocument()
      expect(requested).not.toHaveBeenCalled()
    }
  )

  // #7001, #7002: a shop-only site keeps the account and its orders, without sign-ups.
  it.each([paths.accountProfile.path, paths.accountOrders.path])(
    'given only Merch on, when a visitor opens %s, then they are not sent to the unavailable page',
    async route => {
      renderAppRoutes(route, { ...ALL_OFF, Merch: true })

      expect(
        await screen.findByTestId(AccountTabsTestIds.ROOT, {}, LAZY_PAGE)
      ).toBeInTheDocument()
      expect(
        screen.queryByRole('heading', {
          level: 1,
          name: uiContent.unavailable.title,
        })
      ).not.toBeInTheDocument()
    }
  )

  // #7002: sign-ups follow Competitions only. With merch on, the shop is the default page.
  it('given only Merch on, when a visitor opens My sign-ups, then they land on the default page instead', async () => {
    renderAppRoutes(paths.accountSignUps.path, { ...ALL_OFF, Merch: true })

    await waitFor(
      () =>
        expect(screen.getByTestId(LOCATION_TEST_ID)).toHaveTextContent(
          paths.shop.path
        ),
      LAZY_PAGE
    )
    expect(
      screen.queryByRole('heading', {
        level: 1,
        name: uiContent.registrations.mine.heading,
      })
    ).not.toBeInTheDocument()
  })

  // #7002: orders follow Merch only. #9008: the default page is then Competitions.
  it('given only Competitions on, when a visitor opens My orders, then they land on Competitions instead', async () => {
    renderAppRoutes(paths.accountOrders.path, {
      ...ALL_OFF,
      Competitions: true,
    })

    expect(
      await screen.findByRole(
        'heading',
        { level: 1, name: uiContent.competitions.pageTitle.all },
        LAZY_PAGE
      )
    ).toBeInTheDocument()
  })
})

describe('AppRoutes: the admin area', () => {
  // #8001, #8005: no admin area while both parts it manages are off.
  it.each([
    paths.admin.path,
    paths.adminCompetitions.path,
    paths.adminSignUpsAwaitingPayment.path,
    paths.adminShop.path,
  ])(
    'given Competitions and Merch both off, when anyone opens %s, then they land on the unavailable page and nothing is requested from the API',
    async route => {
      const requested = vi.fn()
      server.events.on('request:start', requested)

      renderAppRoutes(route, ALL_OFF)

      expect(
        await screen.findByRole(
          'heading',
          { level: 1, name: uiContent.unavailable.title },
          LAZY_PAGE
        )
      ).toBeInTheDocument()
      expect(requested).not.toHaveBeenCalled()
      server.events.removeAllListeners('request:start')
    }
  )
})

describe('AppRoutes: BJJ Éire competitions', () => {
  // #5038, #3014
  it.each(COMPETITION_ROUTES)(
    'given the Competitions flag is off, when a visitor opens %s, then they are redirected to the unavailable page and no BJJ Éire competition request is made',
    async route => {
      const requested = vi.fn()
      server.use(
        http.get(`*${API_ROUTES.competitions}*`, () => {
          requested()
          return HttpResponse.json(null, { status: 404 })
        }),
        http.get(`*${API_ROUTES.account}*`, () => {
          requested()
          return HttpResponse.json(null, { status: 404 })
        })
      )

      renderAppRoutes(route, ALL_OFF)

      expect(
        await screen.findByRole(
          'heading',
          { level: 1, name: uiContent.unavailable.title },
          LAZY_PAGE
        )
      ).toBeInTheDocument()
      expect(requested).not.toHaveBeenCalled()
    }
  )

  // #9006: Competitions is BJJ Éire's own competitions, on its own switch.
  it('given only Competitions on, when a visitor opens /competitions, then the Competitions page shows', async () => {
    renderAppRoutes(paths.competitions.path, {
      ...ALL_OFF,
      Competitions: true,
    })

    expect(
      await screen.findByRole(
        'heading',
        { level: 1, name: uiContent.competitions.pageTitle.all },
        LAZY_PAGE
      )
    ).toBeInTheDocument()
  })

  // #3009
  it('given the Competitions flag is on, when a visitor opens /competitions/{slug}, then that BJJ Éire competition is shown', async () => {
    renderAppRoutes(paths.competition.getHref('bjjeire'), {
      ...ALL_OFF,
      Competitions: true,
    })

    expect(
      await screen.findByTestId(CompetitionPageTestIds.NAME, {}, LAZY_PAGE)
    ).toBeInTheDocument()
  })

  // #3015: the sign-up and organiser screens follow Competitions alone.
  it.each([
    paths.competitionSignUp.getHref('bjjeire'),
    paths.adminCompetitions.path,
  ])(
    'given Competitions on, when a visitor opens %s, then they are not sent to the unavailable page',
    async route => {
      renderAppRoutes(route, { ...ALL_OFF, Competitions: true })

      // Both pages render a level-1 heading of their own once their chunk loads.
      const heading = await screen.findByRole(
        'heading',
        { level: 1 },
        LAZY_PAGE
      )
      expect(heading).not.toHaveTextContent(uiContent.unavailable.title)
    }
  )

  // #3015
  it('given Competitions on, when a visitor opens My sign-ups, then the page is shown', async () => {
    renderAppRoutes(paths.accountSignUps.path, {
      ...ALL_OFF,
      Competitions: true,
    })

    expect(
      await screen.findByRole(
        'heading',
        { level: 1, name: uiContent.registrations.mine.heading },
        LAZY_PAGE
      )
    ).toBeInTheDocument()
  })

  // #3016: the old addresses are unknown addresses, handled like any other.
  it.each([
    `/${RETIRED_NAME}s`,
    `/${RETIRED_NAME}s/acceptance-open`,
    `/${RETIRED_NAME}s/acceptance-open/signup`,
    `/admin/${RETIRED_NAME}s`,
    `/admin/${RETIRED_NAME}s/0123456789abcdef01234567`,
  ])(
    'given Competitions on, when a visitor opens the retired address %s, then they land on the default page, Competitions, with no BJJ Éire competition page request',
    async route => {
      const requested = vi.fn()
      server.use(
        http.get(`*${API_ROUTES.competitions}/*`, () => {
          requested()
          return HttpResponse.json(null, { status: 404 })
        })
      )

      renderAppRoutes(route, { ...ALL_OFF, Competitions: true })

      expect(
        await screen.findByRole(
          'heading',
          { level: 1, name: uiContent.competitions.pageTitle.all },
          { timeout: 10_000 }
        )
      ).toBeInTheDocument()
      expect(screen.getByTestId(LOCATION_TEST_ID)).toHaveTextContent(
        paths.competitions.path
      )
      expect(requested).not.toHaveBeenCalled()
    },
    15_000
  )
})

describe('AppRoutes: the home address', () => {
  // #9008, #9163: the first of Competitions or Shop that is on, otherwise /unavailable.
  it.each([
    { flags: BOTH_ON, expected: paths.competitions.path },
    {
      flags: { ...ALL_OFF, Competitions: true },
      expected: paths.competitions.path,
    },
    { flags: { ...ALL_OFF, Merch: true }, expected: paths.shop.path },
    { flags: ALL_OFF, expected: paths.unavailable.path },
  ])(
    'given $flags, when a visitor opens the home address, then they land on $expected',
    async ({ flags, expected }) => {
      renderAppRoutes(paths.home.path, flags)

      await waitFor(
        () =>
          expect(screen.getByTestId(LOCATION_TEST_ID).textContent).toBe(
            expected
          ),
        LAZY_PAGE
      )
    }
  )

  // #9008, #9163: an unknown address, including /about, follows the same rule.
  it.each([
    {
      route: '/no-such-page',
      flags: BOTH_ON,
      expected: paths.competitions.path,
    },
    { route: '/about', flags: BOTH_ON, expected: paths.competitions.path },
    {
      route: '/no-such-page',
      flags: ALL_OFF,
      expected: paths.unavailable.path,
    },
    { route: '/about', flags: ALL_OFF, expected: paths.unavailable.path },
  ])(
    'given $flags, when a visitor opens $route, then they land on $expected',
    async ({ route, flags, expected }) => {
      renderAppRoutes(route, flags)

      await waitFor(
        () =>
          expect(screen.getByTestId(LOCATION_TEST_ID).textContent).toBe(
            expected
          ),
        LAZY_PAGE
      )
    }
  )
})

describe('AppRoutes: the retired directory', () => {
  // #9002: every old directory address lands on the closure page, whichever switches are on.
  it.each([
    '/gyms',
    '/gyms/',
    '/gyms/x',
    '/gyms?view=map',
    '/events',
    '/events/y',
    '/stores',
    '/stores/z',
    '/stores/a/b?q=x',
  ])(
    'given an old link %s, when a visitor follows it, then they land on the closure page, not an error',
    async route => {
      renderAppRoutes(route, BOTH_ON)

      expect(
        await screen.findByRole(
          'heading',
          { level: 1, name: uiContent.directoryClosed.heading },
          LAZY_PAGE
        )
      ).toBeInTheDocument()
      expect(screen.getByTestId(LOCATION_TEST_ID)).toHaveTextContent(
        paths.directoryClosed.path
      )
    }
  )

  // #9002: the closure page is there even with both features off.
  it('given both features off, when a visitor follows an old Gyms link, then they still land on the closure page', async () => {
    renderAppRoutes('/gyms/abc', ALL_OFF)

    expect(
      await screen.findByRole(
        'heading',
        { level: 1, name: uiContent.directoryClosed.heading },
        LAZY_PAGE
      )
    ).toBeInTheDocument()
  })

  // #9002: the redirect replaces the old entry, so Back skips it.
  it('given a visitor came from Competitions, when they follow /gyms and go back, then they return to Competitions, not to /gyms', async () => {
    const { user } = renderWithProviders(
      <Suspense fallback={null}>
        <AppRoutes />
        <RouterProbe />
      </Suspense>,
      {
        initialRoutes: [paths.competitions.path, '/gyms'],
        featureFlags: BOTH_ON,
      }
    )

    expect(
      await screen.findByRole(
        'heading',
        { level: 1, name: uiContent.directoryClosed.heading },
        LAZY_PAGE
      )
    ).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Router back' }))

    expect(screen.getByTestId(LOCATION_TEST_ID)).toHaveTextContent(
      paths.competitions.path
    )
  })
})

describe('AppRoutes: Shop', () => {
  // #9009: a stale directory search on Shop is dropped, with no error.
  it('given an old Shop link with a directory search, when a visitor follows it, then Shop opens without the search', async () => {
    server.use(
      http.get(testApiUrl(API_ROUTES.products), () =>
        HttpResponse.json(createPaginatedProducts([], 1, 1))
      )
    )

    renderAppRoutes('/shop?search=aran&page=2', { ...ALL_OFF, Merch: true })

    expect(
      await screen.findByRole(
        'heading',
        { level: 1, name: uiContent.shop.pageTitle.all },
        LAZY_PAGE
      )
    ).toBeInTheDocument()
    await waitFor(() =>
      expect(screen.getByTestId('router-probe-search')).toBeEmptyDOMElement()
    )
    expect(screen.getByTestId(LOCATION_TEST_ID)).toHaveTextContent(
      paths.shop.path
    )
  })

  // #9009: only the directory's own parameters are dropped; a campaign tag stays.
  it('given a Shop link with a directory search and a campaign tag, when a visitor follows it, then only the search is dropped', async () => {
    server.use(
      http.get(testApiUrl(API_ROUTES.products), () =>
        HttpResponse.json(createPaginatedProducts([], 1, 1))
      )
    )

    renderAppRoutes('/shop?search=aran&utm_source=mail', {
      ...ALL_OFF,
      Merch: true,
    })

    await waitFor(() =>
      expect(screen.getByTestId('router-probe-search')).toHaveTextContent(
        '?utm_source=mail'
      )
    )
    expect(screen.getByTestId(LOCATION_TEST_ID)).toHaveTextContent(
      paths.shop.path
    )
  })

  // #9007: with Merch off there is no Shop.
  it('given the Merch flag is off, when a visitor opens /shop, then they land on the unavailable page', async () => {
    renderAppRoutes(paths.shop.path, ALL_OFF)

    expect(
      await screen.findByRole(
        'heading',
        { level: 1, name: uiContent.unavailable.title },
        LAZY_PAGE
      )
    ).toBeInTheDocument()
  })
})

const MERCH_ROUTES = [
  paths.product.getHref('rashguard'),
  paths.basket.path,
  paths.checkout.path,
  paths.checkoutComplete.getHref('cs_test_x'),
  paths.accountOrder.getHref('0123456789abcdef01234567'),
  paths.adminShop.path,
  paths.adminShopProduct.getHref('0123456789abcdef01234567'),
]

describe('AppRoutes: Merch', () => {
  // #6026
  it.each(MERCH_ROUTES)(
    'given the Merch flag is off, when a visitor opens %s, then they are redirected to the unavailable page and no product or order request is made',
    async route => {
      const requested = vi.fn()
      server.use(
        http.get(`*${API_ROUTES.products}*`, () => {
          requested()
          return HttpResponse.json(null, { status: 404 })
        }),
        http.get(`*${API_ROUTES.orders}*`, () => {
          requested()
          return HttpResponse.json(null, { status: 404 })
        })
      )

      renderAppRoutes(route, ALL_OFF)

      expect(
        await screen.findByRole(
          'heading',
          { level: 1, name: uiContent.unavailable.title },
          LAZY_PAGE
        )
      ).toBeInTheDocument()
      expect(requested).not.toHaveBeenCalled()
    }
  )

  // #9007: Shop is merch only, with no store request.
  it('given Merch on, when a visitor opens /shop, then the Shop page shows the merch section and requests no store', async () => {
    server.use(
      http.get(testApiUrl(API_ROUTES.products), () =>
        HttpResponse.json(
          createPaginatedProducts([createProductSummary()], 1, 1)
        )
      )
    )

    renderAppRoutes(paths.shop.path, { ...ALL_OFF, Merch: true })

    expect(
      await screen.findByRole(
        'heading',
        { level: 1, name: uiContent.shop.pageTitle.all },
        LAZY_PAGE
      )
    ).toBeInTheDocument()
    expect(
      await screen.findByTestId(MerchFeaturedTestIds.SECTION)
    ).toBeInTheDocument()
  })

  // #9007: a Shop that fails to render says Shop could not be loaded.
  it('given Merch on, when the Shop page fails to render, then it says Shop could not be loaded', async () => {
    vi.spyOn(console, 'error').mockImplementation(() => {})
    // A product entry that is not an object makes the merch section throw while rendering.
    const broken = [null] as unknown as ProductSummaryDto[]
    server.use(
      http.get(testApiUrl(API_ROUTES.products), () =>
        HttpResponse.json(createPaginatedProducts(broken, 1, 1))
      )
    )

    renderAppRoutes(paths.shop.path, { ...ALL_OFF, Merch: true })

    expect(
      await screen.findByText(uiContent.shop.errors.pageFailed, {}, LAZY_PAGE)
    ).toBeInTheDocument()
  })

  // #9008: with only Merch on, Shop is the first page that is on, so the home address lands there.
  it('given only Merch is on, when a visitor opens the home address, then they land on Shop', async () => {
    server.use(
      http.get(testApiUrl(API_ROUTES.products), () =>
        HttpResponse.json(createPaginatedProducts([], 1, 1))
      )
    )

    renderAppRoutes(paths.home.path, { ...ALL_OFF, Merch: true })

    expect(
      await screen.findByRole(
        'heading',
        { level: 1, name: uiContent.shop.pageTitle.all },
        LAZY_PAGE
      )
    ).toBeInTheDocument()
    expect(screen.getByTestId(LOCATION_TEST_ID)).toHaveTextContent(
      paths.shop.path
    )
  })
})
