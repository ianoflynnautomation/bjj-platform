import { http, HttpResponse, type JsonBodyType } from 'msw'
import { Route, Routes } from 'react-router'
import { API_ROUTES } from '@/config/api-routes'
import { paths } from '@/config/paths'
import { server } from '@/testing/msw/server'
import { renderWithProviders } from '@/testing/render-utils'
import { testApiUrl } from '@/testing/seed-helpers'
import { createPaginatedProducts } from '@/testing/factories/product.factory'
import {
  createDelivery,
  createPaginatedOrders,
} from '@/testing/factories/order.factory'
import type {
  AccountOrderDto,
  AccountOrderSummaryDto,
  CheckoutStatusDto,
  CreateOrderCommand,
  OrderCheckoutDto,
} from '@/types/orders'
import type { ProductDto, ProductSummaryDto } from '@/types/products'
import BasketPage from '@/pages/BasketPage'
import CheckoutPage from '@/pages/CheckoutPage'
import AccountOrderPage from '@/pages/AccountOrderPage'
import AccountOrdersPage from '@/pages/AccountOrdersPage'
import CheckoutCompletePage from '@/pages/CheckoutCompletePage'
import ProductPage from '@/pages/ProductPage'
import { PRODUCTS_API } from './merch-test-helpers'

export const ORDERS_API = testApiUrl(API_ROUTES.orders)
export const ACCOUNT_ORDERS_API = testApiUrl(`${API_ROUTES.account}/orders`)

function summaryOf(product: ProductDto): ProductSummaryDto {
  return {
    id: product.id,
    slug: product.slug,
    name: product.name,
    kind: product.kind,
    priceCents: product.priceCents,
    currency: product.currency,
    photo: product.photos[0] ?? null,
    soldOut: product.soldOut,
  }
}

/** The published catalogue the basket reads its names, prices and availability from. */
export function seedCatalogue(products: ProductDto[]): void {
  server.use(
    http.get(PRODUCTS_API, () =>
      HttpResponse.json(createPaginatedProducts(products.map(summaryOf), 1, 1))
    ),
    ...products.map(product =>
      http.get(`${PRODUCTS_API}/${product.slug}`, () =>
        HttpResponse.json(product)
      )
    )
  )
}

export function seedDelivery(deliveryFeeCents = 650): void {
  server.use(
    http.get(`${ORDERS_API}/delivery`, () =>
      HttpResponse.json(createDelivery({ deliveryFeeCents }))
    )
  )
}

/** Answers POST /order; returns what each request sent and its headers. */
export function captureCreateOrder(
  respond: () => { status: number; body: JsonBodyType }
): {
  bodies: () => CreateOrderCommand[]
  authorizations: () => (string | null)[]
} {
  const bodies: CreateOrderCommand[] = []
  const authorizations: (string | null)[] = []
  server.use(
    http.post(ORDERS_API, async ({ request }) => {
      bodies.push((await request.json()) as CreateOrderCommand)
      authorizations.push(request.headers.get('Authorization'))
      const { status, body } = respond()
      return HttpResponse.json(body, { status })
    })
  )
  return {
    bodies: (): CreateOrderCommand[] => bodies,
    authorizations: (): (string | null)[] => authorizations,
  }
}

export function orderCreated(
  checkout: OrderCheckoutDto
): () => { status: number; body: JsonBodyType } {
  return () => ({ status: 201, body: { ...checkout } })
}

export function problem(
  status: number,
  type: string,
  extra: Record<string, JsonBodyType> = {}
): () => { status: number; body: JsonBodyType } {
  return () => ({
    status,
    body: { type, title: 'Conflict', status, detail: 'Refused.', ...extra },
  })
}

/**
 * Answers GET /order/checkout-status for one session; successive reads return
 * the states in turn, then the last. Any other session is 404.
 */
export function seedCheckoutStatus(
  session: string,
  ...statuses: CheckoutStatusDto[]
): { reads: () => number } {
  let reads = 0
  server.use(
    http.get(`${ORDERS_API}/checkout-status`, ({ request }) => {
      if (new URL(request.url).searchParams.get('session') !== session) {
        return HttpResponse.json(
          { type: 'urn:bjjeire:not-found', title: 'Resource Not Found' },
          { status: 404 }
        )
      }
      reads += 1
      return HttpResponse.json({
        ...statuses[Math.min(reads - 1, statuses.length - 1)],
      })
    })
  )
  return { reads: (): number => reads }
}

/**
 * Answers GET /account/orders with these rows, a page at a time as the API
 * does; returns each request's Authorization.
 */
export function seedOwnOrders(orders: AccountOrderSummaryDto[]): {
  authorizations: () => (string | null)[]
} {
  const authorizations: (string | null)[] = []
  server.use(
    http.get(ACCOUNT_ORDERS_API, ({ request }) => {
      authorizations.push(request.headers.get('Authorization'))
      const query = new URL(request.url).searchParams
      const page = Number(query.get('page') ?? '1')
      const size = Number(query.get('pageSize') ?? '20')
      return HttpResponse.json(createPaginatedOrders(orders, page, size))
    })
  )
  return { authorizations: (): (string | null)[] => authorizations }
}

/** Answers GET /account/orders/{id} with the order, or 404 when it is null (#7010). */
export function seedOwnOrder(id: string, order: AccountOrderDto | null): void {
  server.use(
    http.get(`${ACCOUNT_ORDERS_API}/${id}`, () =>
      order === null
        ? HttpResponse.json(
            { type: 'urn:bjjeire:not-found', title: 'Resource Not Found' },
            { status: 404 }
          )
        : HttpResponse.json({ ...order })
    )
  )
}

/** Answers POST /account/orders/{id}/checkout. */
export function captureResumeOwnCheckout(
  id: string,
  respond: () => { status: number; body: JsonBodyType }
): { calls: () => number } {
  let calls = 0
  server.use(
    http.post(`${ACCOUNT_ORDERS_API}/${id}/checkout`, () => {
      calls += 1
      const { status, body } = respond()
      return HttpResponse.json(body, { status })
    })
  )
  return { calls: (): number => calls }
}

/** The shop's guest pages, as the app routes them, with merch switched on. */
export function renderShopRoute(
  route: string,
  options: { productionCache?: boolean } = {}
): ReturnType<typeof renderWithProviders> {
  return renderWithProviders(
    <Routes>
      <Route path={paths.product.path} element={<ProductPage />} />
      <Route path={paths.basket.path} element={<BasketPage />} />
      <Route path={paths.checkout.path} element={<CheckoutPage />} />
      <Route
        path={paths.checkoutComplete.path}
        element={<CheckoutCompletePage />}
      />
      <Route path={paths.accountOrders.path} element={<AccountOrdersPage />} />
      <Route path={paths.accountOrder.path} element={<AccountOrderPage />} />
      <Route path={paths.shop.path} element={<p>Shop</p>} />
    </Routes>,
    {
      initialRoutes: [route],
      featureFlags: { Merch: true },
      productionCache: options.productionCache,
    }
  )
}
