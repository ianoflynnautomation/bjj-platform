import { http, HttpResponse } from 'msw'
import { Route, Routes } from 'react-router'
import { API_ROUTES } from '@/config/api-routes'
import { paths } from '@/config/paths'
import { server } from '@/testing/msw/server'
import { renderWithProviders } from '@/testing/render-utils'
import { testApiUrl } from '@/testing/seed-helpers'
import { createPaginatedProducts } from '@/testing/factories/product.factory'
import type {
  AdminProductDto,
  CreateProductCommand,
  StockCommand,
  UpdateProductCommand,
} from '@/types/products'
import type {
  AdminOrderDto,
  DashboardDto,
  DispatchCommand,
  RefundCommand,
  ShopSettingsCommand,
  ShopSettingsDto,
} from '@/types/orders'
import AdminShopDashboardPage from '@/pages/AdminShopDashboardPage'
import AdminShopPage from '@/pages/AdminShopPage'
import AdminShopProductPage from '@/pages/AdminShopProductPage'

export const PRODUCTS_ADMIN_API = testApiUrl(API_ROUTES.productsAdmin)
export const ADMIN_PRODUCT_PROBE = 'admin-product-probe'

export interface Captured<T> {
  calls: T[]
  authorization: (string | null)[]
}

function capture<T>(): Captured<T> {
  return { calls: [], authorization: [] }
}

export function seedAdminProducts(products: AdminProductDto[]): Captured<null> {
  const captured = capture<null>()
  server.use(
    http.get(PRODUCTS_ADMIN_API, ({ request }) => {
      captured.calls.push(null)
      captured.authorization.push(request.headers.get('Authorization'))
      return HttpResponse.json(createPaginatedProducts(products, 1, 1))
    })
  )
  return captured
}

/** Answers each read of one product with the next copy, then keeps repeating the last. */
export function seedAdminProduct(...copies: AdminProductDto[]): Captured<null> {
  const captured = capture<null>()
  let read = 0
  server.use(
    http.get(`${PRODUCTS_ADMIN_API}/${copies[0].id}`, ({ request }) => {
      captured.calls.push(null)
      captured.authorization.push(request.headers.get('Authorization'))
      const copy = copies[Math.min(read, copies.length - 1)]
      read++
      return HttpResponse.json(copy)
    })
  )
  return captured
}

export function seedCreateProduct(
  respond: (command: CreateProductCommand) => AdminProductDto
): Captured<CreateProductCommand> {
  const captured = capture<CreateProductCommand>()
  server.use(
    http.post(PRODUCTS_ADMIN_API, async ({ request }) => {
      const command = (await request.json()) as CreateProductCommand
      captured.calls.push(command)
      captured.authorization.push(request.headers.get('Authorization'))
      return HttpResponse.json(respond(command), { status: 201 })
    })
  )
  return captured
}

export function seedUpdateProduct(
  id: string,
  respond: (command: UpdateProductCommand) => AdminProductDto
): Captured<UpdateProductCommand> {
  const captured = capture<UpdateProductCommand>()
  server.use(
    http.put(`${PRODUCTS_ADMIN_API}/${id}`, async ({ request }) => {
      const command = (await request.json()) as UpdateProductCommand
      captured.calls.push(command)
      captured.authorization.push(request.headers.get('Authorization'))
      return HttpResponse.json(respond(command))
    })
  )
  return captured
}

export function seedSetStock(
  id: string,
  respond: (command: StockCommand) => AdminProductDto
): Captured<StockCommand> {
  const captured = capture<StockCommand>()
  server.use(
    http.put(`${PRODUCTS_ADMIN_API}/${id}/stock`, async ({ request }) => {
      const command = (await request.json()) as StockCommand
      captured.calls.push(command)
      captured.authorization.push(request.headers.get('Authorization'))
      return HttpResponse.json(respond(command))
    })
  )
  return captured
}

export function seedProductAction(
  id: string,
  action: 'publish' | 'hide',
  respond: () => AdminProductDto
): Captured<null> {
  const captured = capture<null>()
  server.use(
    http.post(`${PRODUCTS_ADMIN_API}/${id}/${action}`, ({ request }) => {
      captured.calls.push(null)
      captured.authorization.push(request.headers.get('Authorization'))
      return HttpResponse.json(respond())
    })
  )
  return captured
}

export function seedDeleteProduct(id: string): Captured<null> {
  const captured = capture<null>()
  server.use(
    http.delete(`${PRODUCTS_ADMIN_API}/${id}`, ({ request }) => {
      captured.calls.push(null)
      captured.authorization.push(request.headers.get('Authorization'))
      return new HttpResponse(null, { status: 204 })
    })
  )
  return captured
}

export function seedUploadPhoto(id: string, sha256: string): Captured<null> {
  const captured = capture<null>()
  server.use(
    http.post(`${PRODUCTS_ADMIN_API}/${id}/photo`, ({ request }) => {
      captured.calls.push(null)
      captured.authorization.push(request.headers.get('Authorization'))
      return HttpResponse.json({ sha256 }, { status: 201 })
    })
  )
  return captured
}

/** A refused write: `method` is the route's method and `path` what follows the product id. */
export function seedProductProblem(
  method: 'get' | 'post' | 'put',
  path: string,
  status: number,
  problem: { type: string; detail?: string; reason?: string }
): void {
  server.use(
    http[method](`${PRODUCTS_ADMIN_API}${path}`, () =>
      HttpResponse.json({ ...problem, status }, { status })
    )
  )
}

const FLAGS = { Merch: true }

/** `productionCache` keeps answers as the app does (five minutes), for a test about what a revisit shows. */
export function renderAdminShopPage(
  initialRoute: string = paths.adminShop.path,
  options: { productionCache?: boolean } = {}
): ReturnType<typeof renderWithProviders> {
  return renderWithProviders(
    <Routes>
      <Route path={paths.adminShop.path} element={<AdminShopPage />} />
      <Route
        path={paths.adminShopProduct.path}
        element={<p data-testid={ADMIN_PRODUCT_PROBE} />}
      />
    </Routes>,
    {
      initialRoutes: [initialRoute],
      featureFlags: FLAGS,
      productionCache: options.productionCache,
    }
  )
}

// ---- Orders and settings (User Story 5) ---------------------------------------------------------------------------

export const ORDERS_ADMIN_API = testApiUrl(API_ROUTES.ordersAdmin)

/** Answers the orders list, filtered by its status parameter, and records each request. */
export function seedAdminOrders(orders: AdminOrderDto[]): {
  requests: URLSearchParams[]
  authorization: (string | null)[]
} {
  const requests: URLSearchParams[] = []
  const authorization: (string | null)[] = []
  server.use(
    http.get(ORDERS_ADMIN_API, ({ request }) => {
      const params = new URL(request.url).searchParams
      if (params.get('format') === 'csv') {
        return undefined
      }
      requests.push(params)
      authorization.push(request.headers.get('Authorization'))
      const status = params.get('status')
      const shown = status
        ? orders.filter(order => order.status === status)
        : orders
      return HttpResponse.json(createPaginatedProducts(shown, 1, 1))
    })
  )
  return { requests, authorization }
}

/** Answers the orders list one page at a time; records the page each request asked for. */
export function seedAdminOrderPages(pages: AdminOrderDto[][]): {
  pagesAsked: number[]
} {
  const pagesAsked: number[] = []
  server.use(
    http.get(ORDERS_ADMIN_API, ({ request }) => {
      const params = new URL(request.url).searchParams
      if (params.get('format') === 'csv') {
        return undefined
      }
      const page = Number(params.get('page') ?? '1')
      pagesAsked.push(page)
      return HttpResponse.json(
        createPaginatedProducts(pages[page - 1] ?? [], page, pages.length)
      )
    })
  )
  return { pagesAsked }
}

export function seedOrdersCsv(csv: string): Captured<URLSearchParams> {
  const captured = capture<URLSearchParams>()
  server.use(
    http.get(ORDERS_ADMIN_API, ({ request }) => {
      const params = new URL(request.url).searchParams
      if (params.get('format') !== 'csv') {
        return undefined
      }
      captured.calls.push(params)
      captured.authorization.push(request.headers.get('Authorization'))
      return new HttpResponse(csv, { headers: { 'Content-Type': 'text/csv' } })
    })
  )
  return captured
}

export function seedDispatch(
  id: string,
  respond: (command: DispatchCommand) => AdminOrderDto
): Captured<DispatchCommand> {
  const captured = capture<DispatchCommand>()
  server.use(
    http.post(`${ORDERS_ADMIN_API}/${id}/dispatch`, async ({ request }) => {
      const command = (await request.json()) as DispatchCommand
      captured.calls.push(command)
      captured.authorization.push(request.headers.get('Authorization'))
      return HttpResponse.json(respond(command))
    })
  )
  return captured
}

export function seedRefund(
  id: string,
  respond: (command: RefundCommand) => AdminOrderDto
): Captured<RefundCommand> {
  const captured = capture<RefundCommand>()
  server.use(
    http.post(`${ORDERS_ADMIN_API}/${id}/refund`, async ({ request }) => {
      const command = (await request.json()) as RefundCommand
      captured.calls.push(command)
      captured.authorization.push(request.headers.get('Authorization'))
      return HttpResponse.json(respond(command))
    })
  )
  return captured
}

export function seedShopSettings(settings: ShopSettingsDto): void {
  server.use(
    http.get(`${ORDERS_ADMIN_API}/settings`, () => HttpResponse.json(settings))
  )
}

export function seedUpdateShopSettings(
  respond: (command: ShopSettingsCommand) => ShopSettingsDto | null
): Captured<ShopSettingsCommand> {
  const captured = capture<ShopSettingsCommand>()
  server.use(
    http.put(`${ORDERS_ADMIN_API}/settings`, async ({ request }) => {
      const command = (await request.json()) as ShopSettingsCommand
      captured.calls.push(command)
      captured.authorization.push(request.headers.get('Authorization'))
      const answer = respond(command)
      return answer === null
        ? HttpResponse.json(
            {
              type: 'urn:bjjeire:conflict',
              status: 409,
              detail:
                'The shop settings were changed by another save. Reload them and retry.',
            },
            { status: 409 }
          )
        : HttpResponse.json(answer)
    })
  )
  return captured
}

export function renderAdminShopProductPage(
  id: string
): ReturnType<typeof renderWithProviders> {
  return renderWithProviders(
    <Routes>
      <Route
        path={paths.adminShopProduct.path}
        element={<AdminShopProductPage />}
      />
      <Route
        path={paths.adminShop.path}
        element={<p data-testid={ADMIN_PRODUCT_PROBE} />}
      />
    </Routes>,
    { initialRoutes: [paths.adminShopProduct.getHref(id)], featureFlags: FLAGS }
  )
}

// ---- Dashboard (User Story 6) --------------------------------------------------------------------------------------

/**
 * Opens the admin area's Sales tab (#8005), at /admin/shop/dashboard since spec 010 slice S5. The Shop tab's page is
 * routed too, so a test can leave the dashboard through the admin tabs and come back. `productionCache` keeps answers
 * as the app does (five minutes).
 */
export function renderAdminDashboardPage(
  options: { productionCache?: boolean } = {}
): ReturnType<typeof renderWithProviders> {
  return renderWithProviders(
    <Routes>
      <Route
        path={paths.adminShopDashboard.path}
        element={<AdminShopDashboardPage />}
      />
      <Route path={paths.adminShop.path} element={<AdminShopPage />} />
    </Routes>,
    {
      initialRoutes: [paths.adminShopDashboard.path],
      featureFlags: FLAGS,
      productionCache: options.productionCache,
    }
  )
}

/** Answers the dashboard with what `respond` builds from the period asked for; records each request's parameters. */
export function seedDashboard(
  respond: (params: URLSearchParams) => DashboardDto
): Captured<URLSearchParams> {
  const captured = capture<URLSearchParams>()
  server.use(
    http.get(`${ORDERS_ADMIN_API}/dashboard`, ({ request }) => {
      const params = new URL(request.url).searchParams
      captured.calls.push(params)
      captured.authorization.push(request.headers.get('Authorization'))
      return HttpResponse.json(respond(params))
    })
  )
  return captured
}

export function seedDashboardError(): void {
  server.use(
    http.get(`${ORDERS_ADMIN_API}/dashboard`, () =>
      HttpResponse.json(
        { type: 'urn:bjjeire:internal-error', status: 500 },
        { status: 500 }
      )
    )
  )
}
