import { api } from '@/lib/api-client'
import { API_RESOURCE_ROUTES } from '@/config/api-routes'
import type {
  AccountOrderDto,
  AccountOrderSummaryDto,
  CheckoutStatusDto,
  CreateOrderCommand,
  OrderCheckoutDto,
  ShopDeliveryDto,
} from '@/types/orders'
import type { PaginatedResponse } from '@/types/common'

export const getDelivery = (): Promise<ShopDeliveryDto> =>
  api.get(`${API_RESOURCE_ROUTES.orders}/delivery`)

/** Carries the account token when someone is signed in, and none for a guest (ADR-0019). */
export const createOrder = (
  command: CreateOrderCommand
): Promise<OrderCheckoutDto> => api.post(API_RESOURCE_ROUTES.orders, command)

/** The return page asks by the Stripe session id in its address (#7011). */
export const getCheckoutStatus = (
  session: string
): Promise<CheckoutStatusDto> =>
  api.get(`${API_RESOURCE_ROUTES.orders}/checkout-status`, {
    params: { session },
  })

const ACCOUNT_ORDERS = `${API_RESOURCE_ROUTES.account}/orders`

/** The API's largest page, and a ceiling well above one shopper's orders. */
const ORDER_PAGE_SIZE = 100
const MAX_ORDER_PAGES = 10

/** Every order linked to the signed-in holder, newest first (#7008: every linked order, not one page). */
export async function getOwnOrders(): Promise<AccountOrderSummaryDto[]> {
  const orders: AccountOrderSummaryDto[] = []
  for (let page = 1; page <= MAX_ORDER_PAGES; page += 1) {
    const response: PaginatedResponse<AccountOrderSummaryDto> = await api.get(
      ACCOUNT_ORDERS,
      { params: { page, pageSize: ORDER_PAGE_SIZE } }
    )
    orders.push(...response.data)
    if (!response.pagination.hasNextPage) {
      break
    }
  }
  return orders
}

/** One order linked to the account; any other answers 404 (#7009, #7010). */
export const getOwnOrder = (id: string): Promise<AccountOrderDto> =>
  api.get(`${ACCOUNT_ORDERS}/${encodeURIComponent(id)}`)

/** The same Stripe page again while the hold lasts (#7008). */
export const resumeOwnCheckout = (id: string): Promise<OrderCheckoutDto> =>
  api.post(`${ACCOUNT_ORDERS}/${encodeURIComponent(id)}/checkout`)
