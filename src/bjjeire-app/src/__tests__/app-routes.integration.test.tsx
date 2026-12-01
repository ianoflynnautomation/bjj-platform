import { Suspense, type ReactElement } from 'react'
import { useLocation } from 'react-router'
import { screen, waitFor } from '@testing-library/react'
import { describe, it, expect, vi } from 'vitest'
import { http, HttpResponse } from 'msw'
import { AppRoutes } from '@/App'
import { API_ROUTES } from '@/config/api-routes'
import { paths } from '@/config/paths'
import { AccountTabsTestIds } from '@/constants/accountDataTestIds'
import { BjjEireCompetitionPageTestIds } from '@/constants/bjjEireCompetitionDataTestIds'
import { MerchFeaturedTestIds } from '@/constants/merchDataTestIds'
import { StoresPageTestIds } from '@/constants/storeDataTestIds'
import {
  createPaginatedProducts,
  createProductSummary,
} from '@/testing/factories/product.factory'
import {
  createPaginatedStores,
  createStore,
} from '@/testing/factories/store.factory'
import { testApiUrl } from '@/testing/seed-helpers'
import type { ProductSummaryDto } from '@/types/products'
import { uiContent } from '@/config/ui-content'
import {
  loadFeatureFlags,
  type FeatureFlagsMap,
} from '@/features/feature-flags'
import { server } from '@/testing/msw/server'
import { RETIRED_NAME } from '@/testing/retired-name'
import { renderWithProviders } from '@/testing/render-utils'
import { RouterProbe } from '@/testing/router-probe'

const LOCATION_TEST_ID = 'router-probe-pathname'

function HashProbe(): ReactElement {
  return <span>hash:{useLocation().hash}</span>
}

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
  BjjEvents: false,
  Gyms: false,
  Competitions: false,
  Stores: false,
  GymsMap: false,
  EventsMap: false,
  BjjEireCompetitions: false,
  Merch: false,
}

// The first render of a lazy page waits for its chunk, which can pass the 1 s default on a busy run.
const LAZY_PAGE = { timeout: 5000 }

const BJJEIRE_COMPETITION_ROUTES = [
  paths.bjjEireCompetition.getHref('bjjeire'),
  paths.bjjEireCompetitionSignUp.getHref('bjjeire'),
  paths.bjjEireCompetitionSignUpComplete.getHref(
    'bjjeire',
    '0123456789abcdef01234567'
  ),
  paths.adminBjjEireCompetitions.path,
  paths.adminBjjEireCompetition.getHref('0123456789abcdef01234567'),
  paths.accountProfile.path,
  paths.accountSignUps.path,
]

describe('AppRoutes: the account', () => {
  // #7001: the account pages exist while either feature that uses accounts is on.
  it.each([paths.accountProfile.path, paths.accountOrders.path])(
    'given BjjEireCompetitions and Merch both off, when a visitor opens %s, then they are redirected to About and no account request is made',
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
          { level: 1, name: uiContent.about.title },
          LAZY_PAGE
        )
      ).toBeInTheDocument()
      expect(requested).not.toHaveBeenCalled()
    }
  )

  // #7001, #7002: a shop-only site keeps the account and its orders, without sign-ups.
  it.each([paths.accountProfile.path, paths.accountOrders.path])(
    'given only Merch on, when a visitor opens %s, then they are not sent to About',
    async route => {
      renderAppRoutes(route, { ...ALL_OFF, Merch: true })

      expect(
        await screen.findByTestId(AccountTabsTestIds.ROOT, {}, LAZY_PAGE)
      ).toBeInTheDocument()
      expect(
        screen.queryByRole('heading', { level: 1, name: uiContent.about.title })
      ).not.toBeInTheDocument()
    }
  )

  // #7002: sign-ups follow BjjEireCompetitions only. With merch on, the shop is the default page.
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

  // #7002: orders follow Merch only.
  it('given only BjjEireCompetitions on, when a visitor opens My orders, then they are redirected to About', async () => {
    renderAppRoutes(paths.accountOrders.path, {
      ...ALL_OFF,
      BjjEireCompetitions: true,
    })

    expect(
      await screen.findByRole(
        'heading',
        { level: 1, name: uiContent.about.title },
        LAZY_PAGE
      )
    ).toBeInTheDocument()
  })
})

describe('AppRoutes: the admin area', () => {
  // #8001, #8005: no admin area while both parts it manages are off.
  it.each([
    paths.admin.path,
    paths.adminBjjEireCompetitions.path,
    paths.adminSignUpsAwaitingPayment.path,
    paths.adminShop.path,
  ])(
    'given BjjEireCompetitions and Merch both off, when anyone opens %s, then they land on About and nothing is requested from the API',
    async route => {
      const requested = vi.fn()
      server.events.on('request:start', requested)

      renderAppRoutes(route, ALL_OFF)

      expect(
        await screen.findByRole(
          'heading',
          { level: 1, name: uiContent.about.title },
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
  it.each(BJJEIRE_COMPETITION_ROUTES)(
    'given the BjjEireCompetitions flag is off, when a visitor opens %s, then they are redirected to About and no BJJ Éire competition request is made',
    async route => {
      const requested = vi.fn()
      server.use(
        http.get(`*${API_ROUTES.bjjEireCompetitions}*`, () => {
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
          { level: 1, name: uiContent.about.title },
          LAZY_PAGE
        )
      ).toBeInTheDocument()
      expect(requested).not.toHaveBeenCalled()
    }
  )

  // #3014: the directory keeps working with the BJJ Éire switch off.
  it('given Competitions on and BjjEireCompetitions off, when a visitor opens /competitions, then the directory listing is shown', async () => {
    renderAppRoutes(paths.competitions.path, { ...ALL_OFF, Competitions: true })

    expect(
      await screen.findByRole(
        'heading',
        { level: 1, name: uiContent.competitions.pageTitle.all },
        LAZY_PAGE
      )
    ).toBeInTheDocument()
  })

  // #3009
  it('given the BjjEireCompetitions flag is on, when a visitor opens /competitions/{slug}, then that BJJ Éire competition is shown', async () => {
    renderAppRoutes(paths.bjjEireCompetition.getHref('bjjeire'), {
      ...ALL_OFF,
      BjjEireCompetitions: true,
    })

    expect(
      await screen.findByTestId(
        BjjEireCompetitionPageTestIds.NAME,
        {},
        LAZY_PAGE
      )
    ).toBeInTheDocument()
  })

  // #3015
  it('given Competitions off and BjjEireCompetitions on, when a visitor opens /competitions, then the listing is unavailable and they land on About', async () => {
    renderAppRoutes(paths.competitions.path, {
      ...ALL_OFF,
      BjjEireCompetitions: true,
    })

    expect(
      await screen.findByRole(
        'heading',
        { level: 1, name: uiContent.about.title },
        LAZY_PAGE
      )
    ).toBeInTheDocument()
  })

  // #3015: the sign-up and organiser screens do not depend on the directory switch.
  it.each([
    paths.bjjEireCompetitionSignUp.getHref('bjjeire'),
    paths.adminBjjEireCompetitions.path,
  ])(
    'given Competitions off and BjjEireCompetitions on, when a visitor opens %s, then they are not sent to About',
    async route => {
      renderAppRoutes(route, { ...ALL_OFF, BjjEireCompetitions: true })

      // Both pages render a level-1 heading of their own once their chunk loads.
      const heading = await screen.findByRole(
        'heading',
        { level: 1 },
        LAZY_PAGE
      )
      expect(heading).not.toHaveTextContent(uiContent.about.title)
    }
  )

  // #3015
  it('given Competitions off and BjjEireCompetitions on, when a visitor opens My sign-ups, then the page is shown', async () => {
    renderAppRoutes(paths.accountSignUps.path, {
      ...ALL_OFF,
      BjjEireCompetitions: true,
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
    'given Gyms, Competitions and BjjEireCompetitions on, when a visitor opens the retired address %s, then they land on the default page with no redirect to Competitions and no BJJ Éire competition request',
    async route => {
      const requested = vi.fn()
      server.use(
        http.get(`*${API_ROUTES.bjjEireCompetitions}/*`, () => {
          requested()
          return HttpResponse.json(null, { status: 404 })
        })
      )

      // Gyms comes first, so the default landing page is /gyms: a redirect
      // to /competitions (or a BJJ Éire competition page) would fail here.
      renderAppRoutes(route, {
        ...ALL_OFF,
        Gyms: true,
        Competitions: true,
        BjjEireCompetitions: true,
      })

      expect(
        await screen.findByRole(
          'heading',
          { level: 2, name: uiContent.gyms.pageTitle.all },
          { timeout: 10_000 }
        )
      ).toBeInTheDocument()
      expect(requested).not.toHaveBeenCalled()
    },
    15_000
  )
})

describe('AppRoutes', () => {
  it('given the Gyms flag is off, when a visitor opens /gyms, then they are redirected to About', async () => {
    renderAppRoutes(paths.gyms.path)

    expect(
      await screen.findByRole('heading', {
        level: 1,
        name: uiContent.about.title,
      })
    ).toBeInTheDocument()
  })

  it('#1014: given the flag fetch fails, when a visitor opens a map link, then every flag is off and Gyms fails closed to About', async () => {
    server.use(
      http.get(`*${API_ROUTES.featureFlags}`, () =>
        HttpResponse.json(null, { status: 500 })
      )
    )
    const flags = await loadFeatureFlags()

    renderAppRoutes(`${paths.gyms.path}?view=map`, flags)

    expect(flags.Gyms).toBe(false)
    expect(flags.GymsMap).toBe(false)
    expect(
      await screen.findByRole('heading', {
        level: 1,
        name: uiContent.about.title,
      })
    ).toBeInTheDocument()
  })
})

describe('AppRoutes: Shop', () => {
  // #4005, #4006
  it('given the Stores flag is on, when a visitor opens /shop, then the Shop page lists the directory', async () => {
    renderAppRoutes(paths.shop.path, { ...ALL_OFF, Stores: true })

    expect(
      await screen.findByRole(
        'heading',
        { level: 1, name: uiContent.shop.pageTitle.all },
        LAZY_PAGE
      )
    ).toBeInTheDocument()
  })

  // #4007
  it.each(['/stores', '/stores/', '/stores/anything', '/stores/a/b?q=x'])(
    'given the Stores flag is on, when a visitor follows the old address %s, then they land on the Shop page at /shop',
    async route => {
      renderAppRoutes(route, { ...ALL_OFF, Gyms: true, Stores: true })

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
    }
  )

  // #4007: the redirect replaces the old entry, so Back skips it.
  it('given a visitor came from Gyms, when they follow /stores and go back, then they return to Gyms, not to /stores', async () => {
    const { user } = renderWithProviders(
      <Suspense fallback={null}>
        <AppRoutes />
        <RouterProbe />
      </Suspense>,
      {
        initialRoutes: [paths.gyms.path, '/stores'],
        featureFlags: { ...ALL_OFF, Gyms: true, Stores: true },
      }
    )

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

    await user.click(screen.getByRole('button', { name: 'Router back' }))

    expect(screen.getByTestId(LOCATION_TEST_ID)).toHaveTextContent(
      paths.gyms.path
    )
  })

  // #4007: a bookmarked search keeps its query on the way to Shop.
  it('given an old Stores link with a search, when a visitor follows it, then Shop opens with the same query', async () => {
    renderAppRoutes('/stores?q=Aran', { ...ALL_OFF, Stores: true })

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
    expect(screen.getByTestId('router-probe-search')).toHaveTextContent(
      '?q=Aran'
    )
  })

  // #4007: a fragment survives too.
  it('given an old Stores link with a fragment, when a visitor follows it, then Shop opens with the same fragment', async () => {
    const { container } = renderWithProviders(
      <Suspense fallback={null}>
        <AppRoutes />
        <HashProbe />
      </Suspense>,
      {
        initialRoutes: ['/stores#top'],
        featureFlags: { ...ALL_OFF, Stores: true },
      }
    )

    expect(
      await screen.findByRole(
        'heading',
        { level: 1, name: uiContent.shop.pageTitle.all },
        LAZY_PAGE
      )
    ).toBeInTheDocument()
    expect(container).toHaveTextContent('hash:#top')
  })

  // #4007, #6028: the redirect does not bypass the switches; with Stores and Merch both off there is no Shop.
  it.each([paths.shop.path, '/stores'])(
    'given the Stores and Merch flags are off, when a visitor opens %s, then they land on About as before',
    async route => {
      renderAppRoutes(route, ALL_OFF)

      expect(
        await screen.findByRole(
          'heading',
          { level: 1, name: uiContent.about.title },
          LAZY_PAGE
        )
      ).toBeInTheDocument()
    }
  )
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
    'given the Merch flag is off, when a visitor opens %s, then they are redirected to About and no product or order request is made',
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
          { level: 1, name: uiContent.about.title },
          LAZY_PAGE
        )
      ).toBeInTheDocument()
      expect(requested).not.toHaveBeenCalled()
    }
  )

  // #6028: deliberately unlike #3015, Shop stays when only its directory is off.
  it('given Stores off and Merch on, when a visitor opens /shop, then the Shop page shows the merch section with no directory, no directory search and no store request', async () => {
    const storesRequested = vi.fn()
    server.use(
      http.get(testApiUrl(API_ROUTES.stores), () => {
        storesRequested()
        return HttpResponse.json(createPaginatedStores([createStore()], 1, 1))
      }),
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
    expect(screen.getByTestId(LOCATION_TEST_ID)).toHaveTextContent(
      paths.shop.path
    )
    expect(
      screen.queryByTestId(StoresPageTestIds.SEARCH)
    ).not.toBeInTheDocument()
    expect(screen.queryByTestId(StoresPageTestIds.LIST)).not.toBeInTheDocument()
    expect(storesRequested).not.toHaveBeenCalled()
  })

  // #6028: an old Stores address still reaches Shop while only merch is on.
  it('given Stores off and Merch on, when a visitor follows /stores, then they land on the Shop page at /shop', async () => {
    server.use(
      http.get(testApiUrl(API_ROUTES.products), () =>
        HttpResponse.json(createPaginatedProducts([], 1, 1))
      )
    )

    renderAppRoutes('/stores', { ...ALL_OFF, Merch: true })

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
    // No product is published: the heading only, with no placeholder and no directory empty state (#6003).
    expect(
      screen.queryByTestId(MerchFeaturedTestIds.SECTION)
    ).not.toBeInTheDocument()
    expect(
      screen.queryByText(uiContent.shop.noData.title)
    ).not.toBeInTheDocument()
  })

  // #6028: a merch-only Shop that fails to render blames Shop, not the switched-off directory.
  it('given Stores off and Merch on, when the Shop page fails to render, then it says Shop could not be loaded', async () => {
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
    expect(
      screen.queryByText(uiContent.shop.errors.loadFailed)
    ).not.toBeInTheDocument()
  })

  // #6028: with only Merch on, Shop is the first page that is on, so the home address lands there.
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
