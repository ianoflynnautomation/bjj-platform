import { api } from '@/lib/api-client'
import { API_RESOURCE_ROUTES } from '@/config/api-routes'
import type { PaginatedResponse } from '@/types/common'
import type {
  AdminProductDto,
  CreateProductCommand,
  PhotoUploadResponse,
  StockCommand,
  UpdateProductCommand,
} from '@/types/products'
import type {
  AdminOrderDto,
  DashboardDto,
  DashboardPeriod,
  DispatchCommand,
  OrderAdminSummaryDto,
  OrderRefundStatus,
  OrderStatus,
  RefundCommand,
  ShopSettingsCommand,
  ShopSettingsDto,
} from '@/types/orders'

const { productsAdmin, ordersAdmin } = API_RESOURCE_ROUTES

const orderPath = (id: string): string =>
  `${ordersAdmin}/${encodeURIComponent(id)}`

/** One page of orders, newest first; every status unless one is given (#6018). */
export const getAdminOrders = (
  status: OrderStatus | null,
  page: number,
  refundStatuses: readonly OrderRefundStatus[] = []
): Promise<PaginatedResponse<AdminOrderDto>> =>
  api.get(ordersAdmin, {
    params: orderFilter(status, refundStatuses, {
      page: String(page),
      pageSize: String(ORDERS_PAGE_SIZE),
    }),
  })

/** The list's filter. A refund status repeats, as `refundStatus=PENDING&refundStatus=FAILED` (#8003). */
function orderFilter(
  status: OrderStatus | null,
  refundStatuses: readonly OrderRefundStatus[],
  base: Record<string, string>
): URLSearchParams {
  const params = new URLSearchParams(base)
  if (status) {
    params.set('status', status)
  }
  for (const refundStatus of refundStatuses) {
    params.append('refundStatus', refundStatus)
  }
  return params
}

/** What the shop has waiting for the organiser, for the admin overview (#8003). */
export const getOrderAdminSummary = (): Promise<OrderAdminSummaryDto> =>
  api.get(`${ordersAdmin}/summary`)

/** Every matching order as CSV text, for a download built in the browser (the request needs the token). */
export const exportAdminOrders = (
  status: OrderStatus | null,
  refundStatuses: readonly OrderRefundStatus[] = []
): Promise<string> =>
  api.get(ordersAdmin, {
    params: orderFilter(status, refundStatuses, { format: 'csv' }),
    responseType: 'text',
  })

/** Marks a paid order sent and mails the shopper (#6019). */
export const dispatchOrder = (
  id: string,
  command: DispatchCommand
): Promise<AdminOrderDto> => api.post(`${orderPath(id)}/dispatch`, command)

/** Cancels an order with a full refund (#6020); asking again retries a failed refund (#6021). */
export const refundOrder = (
  id: string,
  command: RefundCommand
): Promise<AdminOrderDto> => api.post(`${orderPath(id)}/refund`, command)

export const getShopSettings = (): Promise<ShopSettingsDto> =>
  api.get(`${ordersAdmin}/settings`)

export const updateShopSettings = (
  command: ShopSettingsCommand
): Promise<ShopSettingsDto> => api.put(`${ordersAdmin}/settings`, command)

/** Orders per page in the organiser's list. */
const ORDERS_PAGE_SIZE = 20

/** The API's largest page: the organiser sees every product at once. */
const ADMIN_PAGE_SIZE = 100

const productPath = (id: string): string =>
  `${productsAdmin}/${encodeURIComponent(id)}`

export const getAdminProducts = (): Promise<
  PaginatedResponse<AdminProductDto>
> => api.get(productsAdmin, { params: { page: 1, pageSize: ADMIN_PAGE_SIZE } })

export const getAdminProduct = (id: string): Promise<AdminProductDto> =>
  api.get(productPath(id))

/** Saves a draft visitors cannot see (#6013). */
export const createProduct = (
  command: CreateProductCommand
): Promise<AdminProductDto> => api.post(productsAdmin, command)

export const updateProduct = (
  id: string,
  command: UpdateProductCommand
): Promise<AdminProductDto> => api.put(productPath(id), command)

/** Needs a photo and a size (#6014). */
export const publishProduct = (id: string): Promise<AdminProductDto> =>
  api.post(`${productPath(id)}/publish`)

export const hideProduct = (id: string): Promise<AdminProductDto> =>
  api.post(`${productPath(id)}/hide`)

/** Shown on Shop on the next read (#6016). */
export const setProductStock = (
  id: string,
  command: StockCommand
): Promise<AdminProductDto> => api.put(`${productPath(id)}/stock`, command)

/** Drafts only. */
export const deleteProduct = (id: string): Promise<void> =>
  api.delete(productPath(id))

/** Adds a photo to the end of the product's photos, reporting progress from 0 to 100. */
export const uploadProductPhoto = (
  id: string,
  file: File,
  onProgress: (percent: number) => void
): Promise<PhotoUploadResponse> => {
  const body = new FormData()
  body.append('file', file)
  return api.post(`${productPath(id)}/photo`, body, {
    // Not the client's JSON default: axios would turn the form into JSON. The browser adds the boundary.
    headers: { 'Content-Type': 'multipart/form-data' },
    onUploadProgress: event => {
      if (event.total) {
        onProgress(Math.round((event.loaded / event.total) * 100))
      }
    },
  })
}

/**
 * Sales and refunds in a period of Irish days, and the stock left now (#6022 to #6024). `from` and `to` are sent for
 * `CUSTOM` only.
 */
export const getDashboard = (
  period: DashboardPeriod,
  from: string,
  to: string
): Promise<DashboardDto> =>
  api.get(`${ordersAdmin}/dashboard`, {
    params: period === 'CUSTOM' ? { period, from, to } : { period },
  })
