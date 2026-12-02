import type {
  AccountOrderDto,
  AccountOrderSummaryDto,
  AdminOrderDto,
  CheckoutStatusDto,
  DashboardDto,
  DashboardProductDto,
  DashboardStockDto,
  OrderAdminSummaryDto,
  OrderCheckoutDto,
  ShopDeliveryDto,
} from '@/types/orders'
import type { PaginatedResponse } from '@/types/common'

let _orderId = 0

export function resetOrderIdCounter(): void {
  _orderId = 0
}

function nextId(): string {
  _orderId += 1
  return `0000000000000000000a${_orderId.toString(16).padStart(4, '0')}`
}

export function createDelivery(
  overrides: Partial<ShopDeliveryDto> = {}
): ShopDeliveryDto {
  return {
    deliveryFeeCents: 650,
    currency: 'EUR',
    countries: ['IE', 'GB-NIR'],
    ...overrides,
  }
}

export function createOrderCheckout(
  overrides: Partial<OrderCheckoutDto> = {}
): OrderCheckoutDto {
  return {
    orderId: nextId(),
    orderNumber: 'BJE-20261123-ABCDEF',
    checkoutUrl: 'https://checkout.stripe.com/c/pay/cs_test_shop_1',
    holdExpiresAt: '2026-11-23T10:30:00Z',
    totalCents: 9650,
    ...overrides,
  }
}

/** An order as the organiser's list shows it: paid and waiting to be sent, unless overridden. */
export function createAdminOrder(
  overrides: Partial<AdminOrderDto> = {}
): AdminOrderDto {
  const order = createOrder()
  return {
    id: order.id,
    number: `BJE-20261123-${order.id.slice(-6).toUpperCase()}`,
    status: 'CONFIRMED',
    createdAt: order.createdAt,
    paidAt: order.paidAt,
    lines: order.lines,
    itemsCents: order.itemsCents,
    deliveryCents: order.deliveryCents,
    totalCents: order.totalCents,
    currency: order.currency,
    email: order.email,
    address: order.address,
    paymentStatus: 'PAID',
    paymentUnconfirmed: false,
    refund: null,
    dispatch: null,
    ...overrides,
  }
}

/** An order as its account sees it: paid and waiting to be sent, unless overridden (#7009). */
export function createOrder(
  overrides: Partial<AccountOrderDto> = {}
): AccountOrderDto {
  return {
    id: nextId(),
    number: 'BJE-20261123-ABCDEF',
    status: 'CONFIRMED',
    lines: [
      {
        productId: '0000000000000000000000a1',
        productName: 'Harp Rashguard',
        kind: 'RASHGUARD',
        sizeId: 'M',
        quantity: 2,
        unitPriceCents: 4500,
        lineCents: 9000,
        photo: null,
      },
    ],
    itemsCents: 9000,
    deliveryCents: 650,
    totalCents: 9650,
    currency: 'EUR',
    email: 'aoife@example.test',
    address: {
      name: 'Aoife Byrne',
      line1: '1 Shop Street',
      line2: null,
      town: 'Galway',
      county: 'Galway',
      postcode: 'H91 E2K3',
      country: 'IE',
      phone: null,
    },
    createdAt: '2026-11-23T10:00:00Z',
    holdExpiresAt: null,
    paidAt: '2026-11-23T10:05:00Z',
    dispatch: null,
    refundStatus: null,
    canResumePayment: false,
    ...overrides,
  }
}

/** One row of the account's orders list (#7008), from a full order. */
export function createOrderSummary(
  overrides: Partial<AccountOrderSummaryDto> = {}
): AccountOrderSummaryDto {
  const order = createOrder()
  return {
    id: order.id,
    number: order.number,
    createdAt: order.createdAt,
    status: order.status,
    lines: order.lines,
    itemCount: order.lines.reduce((sum, line) => sum + line.quantity, 0),
    totalCents: order.totalCents,
    currency: order.currency,
    canResumePayment: false,
    ...overrides,
  }
}

export function createCheckoutStatus(
  overrides: Partial<CheckoutStatusDto> = {}
): CheckoutStatusDto {
  return {
    orderNumber: 'BJE-20261123-ABCDEF',
    paymentState: 'CONFIRMED',
    ...overrides,
  }
}

/** One page of the account's orders. */
export function createPaginatedOrders(
  orders: AccountOrderSummaryDto[],
  page = 1,
  pageSize = 20
): PaginatedResponse<AccountOrderSummaryDto> {
  const totalPages = Math.max(1, Math.ceil(orders.length / pageSize))
  return {
    data: orders.slice((page - 1) * pageSize, page * pageSize),
    pagination: {
      totalItems: orders.length,
      currentPage: page,
      pageSize,
      totalPages,
      hasNextPage: page < totalPages,
      hasPreviousPage: page > 1,
      nextPageUrl: null,
      previousPageUrl: null,
    },
  }
}

export function createOrderAdminSummary(
  overrides: Partial<OrderAdminSummaryDto> = {}
): OrderAdminSummaryDto {
  return { awaitingDispatch: 3, unsettledRefunds: 1, ...overrides }
}

/** One product's sales in the dashboard: a rashguard, M and L, unless overridden. */
export function createDashboardProduct(
  overrides: Partial<DashboardProductDto> = {}
): DashboardProductDto {
  return {
    productId: nextId(),
    name: 'BJJ Éire Harp Rashguard',
    kind: 'RASHGUARD',
    units: 3,
    cents: 13500,
    bySize: [
      { sizeId: 'M', units: 2, cents: 9000 },
      { sizeId: 'L', units: 1, cents: 4500 },
    ],
    ...overrides,
  }
}

/** One product size's stock in the dashboard: plenty left, unless overridden. */
export function createDashboardStock(
  overrides: Partial<DashboardStockDto> = {}
): DashboardStockDto {
  return {
    productId: nextId(),
    name: 'BJJ Éire Harp Rashguard',
    sizeId: 'M',
    available: 20,
    low: false,
    soldOut: false,
    ...overrides,
  }
}

/** The organiser's dashboard for today: three orders, one refunded, unless overridden. */
export function createDashboard(
  overrides: Partial<DashboardDto> = {}
): DashboardDto {
  return {
    period: 'TODAY',
    from: '2026-11-23',
    to: '2026-11-23',
    orders: 3,
    takenCents: 16500,
    refundedCents: 4500,
    netCents: 12000,
    currency: 'EUR',
    lowStockLevel: 5,
    byProduct: [createDashboardProduct()],
    stock: [createDashboardStock()],
    ...overrides,
  }
}
