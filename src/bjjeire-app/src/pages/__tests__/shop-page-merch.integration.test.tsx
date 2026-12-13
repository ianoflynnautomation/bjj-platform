import { screen, waitFor, within } from '@testing-library/react'
import { http } from 'msw'
import { describe, it, expect, vi } from 'vitest'
import { API_BASE_PATH } from '@/config/api-routes'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import {
  MerchCardTestIds,
  MerchFeaturedTestIds,
} from '@/constants/merchDataTestIds'
import {
  PRODUCTS_API,
  renderShopPage,
  seedProducts,
  seedProductsError,
  seedProductsPending,
} from '@/features/merch/testing/merch-test-helpers'
import {
  createProductSummary,
  photoHash,
} from '@/testing/factories/product.factory'
import { server } from '@/testing/msw/server'
import { testApiUrl } from '@/testing/seed-helpers'

const { merch } = uiContent
const ON = { Merch: true }
const RETIRED_STORES_ROUTE = `${API_BASE_PATH}/store`

function catalogue(): ReturnType<typeof createProductSummary>[] {
  // The API returns them by kind, then name; the page keeps that order.
  return [
    createProductSummary({
      name: 'Harp Rashguard',
      slug: 'harp-rashguard',
      kind: 'RASHGUARD',
      priceCents: 4500,
      photo: photoHash(7),
    }),
    createProductSummary({
      name: 'Competition Shorts',
      slug: 'competition-shorts',
      kind: 'SHORTS',
      priceCents: 3500,
      soldOut: true,
    }),
  ]
}

async function findSection(): Promise<HTMLElement> {
  return screen.findByTestId(MerchFeaturedTestIds.SECTION)
}

describe('ShopPage: BJJ Éire merch section', () => {
  // #6001
  it('given published products, when a visitor opens Shop, then a "BJJ Éire merch" section shows each product with photo, name, kind, euro price and an Out of stock mark when no size is in stock', async () => {
    seedProducts(catalogue())
    renderShopPage(ON)

    const section = await findSection()
    expect(
      within(section).getByRole('heading', {
        level: 2,
        name: merch.section.title,
      })
    ).toBeInTheDocument()
    const cards = within(section).getAllByTestId(MerchFeaturedTestIds.CARD)
    expect(
      cards.map(
        card => within(card).getByTestId(MerchCardTestIds.NAME).textContent
      )
    ).toEqual(['Harp Rashguard', 'Competition Shorts'])

    const first = within(cards[0])
    expect(first.getByTestId(MerchCardTestIds.KIND)).toHaveTextContent(
      merch.kinds.RASHGUARD
    )
    expect(first.getByTestId(MerchCardTestIds.PRICE)).toHaveTextContent(
      '€45.00'
    )
    const image = first.getByTestId(MerchCardTestIds.IMAGE)
    expect(image.getAttribute('src')).toMatch(
      new RegExp(`/api/v1/product/photo/${photoHash(7)}$`)
    )
    expect(image).toHaveAttribute('alt', 'Harp Rashguard')
    expect(
      first.queryByTestId(MerchCardTestIds.OUT_OF_STOCK)
    ).not.toBeInTheDocument()
    expect(first.getByTestId(MerchCardTestIds.LINK)).toHaveAttribute(
      'href',
      paths.product.getHref('harp-rashguard')
    )

    expect(
      within(cards[1]).getByTestId(MerchCardTestIds.OUT_OF_STOCK)
    ).toHaveTextContent(merch.card.outOfStock)
  })

  // #6001: each card shows its own product's kind, price and stock mark, not a neighbour's.
  it('given one product of each kind with different prices and stock, when a visitor opens Shop, then every card shows its own kind, euro price to the cent and Out of stock mark', async () => {
    seedProducts([
      createProductSummary({
        name: 'Harp Rashguard',
        kind: 'RASHGUARD',
        priceCents: 4550,
        soldOut: true,
      }),
      createProductSummary({
        name: 'Competition Shorts',
        kind: 'SHORTS',
        priceCents: 3505,
        soldOut: false,
      }),
      createProductSummary({
        name: 'Logo T-Shirt',
        kind: 'T_SHIRT',
        priceCents: 1999,
        soldOut: true,
      }),
    ])
    renderShopPage(ON)

    const section = await findSection()
    const cards = within(section)
      .getAllByTestId(MerchFeaturedTestIds.CARD)
      .map(card => {
        const shown = within(card)
        return {
          name: shown.getByTestId(MerchCardTestIds.NAME).textContent,
          kind: shown.getByTestId(MerchCardTestIds.KIND).textContent,
          price: shown.getByTestId(MerchCardTestIds.PRICE).textContent,
          outOfStock:
            shown.queryByTestId(MerchCardTestIds.OUT_OF_STOCK)?.textContent ??
            null,
        }
      })
    expect(cards).toEqual([
      {
        name: 'Harp Rashguard',
        kind: merch.kinds.RASHGUARD,
        price: '€45.50',
        outOfStock: merch.card.outOfStock,
      },
      {
        name: 'Competition Shorts',
        kind: merch.kinds.SHORTS,
        price: '€35.05',
        outOfStock: null,
      },
      {
        name: 'Logo T-Shirt',
        kind: merch.kinds.T_SHIRT,
        price: '€19.99',
        outOfStock: merch.card.outOfStock,
      },
    ])
  })

  // #6001: a product saved without a photo yet still has a card.
  // #9198: and a neutral decorative placeholder holds the image's place.
  it('given a product with no photo, when its card renders, then it shows a neutral placeholder and no broken image', async () => {
    seedProducts([createProductSummary({ name: 'Logo Tee', photo: null })])
    renderShopPage(ON)

    const section = await findSection()
    expect(
      within(section).queryByTestId(MerchCardTestIds.IMAGE)
    ).not.toBeInTheDocument()
    expect(
      within(section).getByTestId(MerchCardTestIds.PLACEHOLDER)
    ).toHaveAttribute('aria-hidden', 'true')
    expect(within(section).getByText('Logo Tee')).toBeInTheDocument()
  })

  // #6003, #9007: the existing empty state: the heading only, no placeholder.
  it('given no product is published, when a visitor opens Shop, then there is no merch section and no placeholder', async () => {
    seedProducts([])
    renderShopPage(ON)

    expect(
      await screen.findByRole('heading', {
        level: 1,
        name: uiContent.shop.pageTitle.all,
      })
    ).toBeInTheDocument()
    await waitFor(() =>
      expect(
        screen.queryByTestId(MerchFeaturedTestIds.SECTION)
      ).not.toBeInTheDocument()
    )
    expect(screen.queryByText(merch.section.title)).not.toBeInTheDocument()
  })

  // #9007: no list of other stores, no store search, no store request.
  it('given published products, when a visitor opens Shop, then there is no store list, no store search and no store request', async () => {
    const storesRequested = vi.fn()
    server.use(
      // The retired store directory's route, which no longer has an API_ROUTES entry (spec 006).
      http.get(testApiUrl(RETIRED_STORES_ROUTE), () => {
        storesRequested()
      })
    )
    seedProducts(catalogue())
    renderShopPage(ON)

    await findSection()
    expect(screen.queryByRole('searchbox')).not.toBeInTheDocument()
    expect(screen.queryByText(/stores?\b/i)).not.toBeInTheDocument()
    expect(storesRequested).not.toHaveBeenCalled()
  })

  // #6026: with Merch off nothing is requested.
  it('given the Merch flag is off, when Shop renders, then no product is requested', async () => {
    const requested = vi.fn()
    server.use(
      http.get(PRODUCTS_API, () => {
        requested()
      })
    )
    renderShopPage({ Merch: false })

    expect(
      await screen.findByRole('heading', {
        level: 1,
        name: uiContent.shop.pageTitle.all,
      })
    ).toBeInTheDocument()
    expect(requested).not.toHaveBeenCalled()
  })

  it('given the products request fails, when a visitor opens Shop, then the merch section is left out with no error', async () => {
    seedProductsError()
    renderShopPage(ON)

    expect(
      await screen.findByRole('heading', {
        level: 1,
        name: uiContent.shop.pageTitle.all,
      })
    ).toBeInTheDocument()
    await waitFor(() =>
      expect(
        screen.queryByTestId(MerchFeaturedTestIds.SECTION)
      ).not.toBeInTheDocument()
    )
    expect(screen.queryAllByRole('button', { name: /retry/i })).toHaveLength(0)
  })

  it('given the products request is still loading, when Shop opens, then the heading shows without the merch section', async () => {
    seedProductsPending()
    renderShopPage(ON)

    expect(
      await screen.findByRole('heading', {
        level: 1,
        name: uiContent.shop.pageTitle.all,
      })
    ).toBeInTheDocument()
    expect(
      screen.queryByTestId(MerchFeaturedTestIds.SECTION)
    ).not.toBeInTheDocument()
  })
})
