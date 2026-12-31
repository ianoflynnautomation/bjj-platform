// BJJ Éire merch guest orders (specs/stc/shop/contract.yaml). Enum values are
// UPPER_SNAKE, as the API publishes them (ADR-0016).
import type { ProductKind, SizeId } from './products'

export type OrderStatus =
  'AWAITING_PAYMENT' | 'CONFIRMED' | 'DISPATCHED' | 'EXPIRED' | 'REFUNDED'

export type OrderRefundStatus = 'PENDING' | 'REFUNDED' | 'FAILED'

export type BasketChangeReason = 'SOLD_OUT' | 'PRICE_CHANGED' | 'UNAVAILABLE'

/** Where BJJ Éire delivers: Ireland, and Northern Ireland as GB with a BT postcode. */
export type DeliveryCountry = 'IE' | 'GB'

export interface DeliveryAddressDto {
  name: string
  line1: string
  line2?: string | null
  town: string
  county: string
  postcode?: string | null
  country: string
  phone?: string | null
}

export interface OrderLineCommand {
  productId: string
  sizeId: SizeId
  quantity: number
  /** The price the shopper was shown; a different current price is refused (#6010). */
  unitPriceCents: number
}

export interface CreateOrderCommand {
  lines: OrderLineCommand[]
  email: string
  address: DeliveryAddressDto
  /** The delivery fee the shopper was shown. */
  deliveryCents: number
  acceptTerms: boolean
}

/** Where to send the shopper to pay. No key: an order is read only through its account (ADR-0019). */
export interface OrderCheckoutDto {
  orderId: string
  orderNumber: string
  checkoutUrl: string
  holdExpiresAt: string
  totalCents: number
}

/** What the page Stripe returns to may say (#7011). */
export const CHECKOUT_PAYMENT_STATES = [
  'AWAITING_PAYMENT',
  'CONFIRMED',
  'NOT_PAID',
] as const
export type CheckoutPaymentState = (typeof CHECKOUT_PAYMENT_STATES)[number]

/** `GET /order/checkout-status`: the order number and payment state, nothing personal (FR-014a). */
export interface CheckoutStatusDto {
  orderNumber: string
  paymentState: CheckoutPaymentState
}

/** One order in the account's list (#7008). */
export interface AccountOrderSummaryDto {
  id: string
  number: string
  createdAt: string
  status: OrderStatus
  lines: OrderLineDto[]
  itemCount: number
  totalCents: number
  currency: string
  canResumePayment: boolean
}

export interface OrderLineDto {
  productId: string
  productName: string
  kind: ProductKind
  sizeId: SizeId
  quantity: number
  unitPriceCents: number
  lineCents: number
  photo?: string | null
}

export interface OrderDispatchDto {
  dispatchedAt: string
  trackingReference?: string | null
}

/** An order as the account it is linked to sees it (#7009). */
export interface AccountOrderDto {
  id: string
  number: string
  status: OrderStatus
  lines: OrderLineDto[]
  itemsCents: number
  deliveryCents: number
  totalCents: number
  currency: string
  email: string
  address: DeliveryAddressDto
  createdAt: string
  holdExpiresAt?: string | null
  paidAt?: string | null
  dispatch?: OrderDispatchDto | null
  refundStatus?: OrderRefundStatus | null
  /** True while the order awaits payment and its hold lasts (#7008). */
  canResumePayment: boolean
}

export type OrderPaymentStatus = 'PENDING' | 'PAID' | 'FAILED'

/** The organiser's view of a refund (#6020, #6021). FAILED means Stripe could not complete it. */
export interface AdminOrderRefundDto {
  status: OrderRefundStatus
  /** Absent for front desk (#9107). */
  amountCents?: number | null
  attempts: number
  requestedAt?: string | null
  completedAt?: string | null
  failureReason?: string | null
}

/** A line of an order in the admin list. The prices are absent for front desk (#9107). */
export type AdminOrderLineDto = Omit<
  OrderLineDto,
  'unitPriceCents' | 'lineCents'
> &
  Partial<Pick<OrderLineDto, 'unitPriceCents' | 'lineCents'>>

/** An order as the organiser fulfils it (#6018). Never the guest's access key. */
export interface AdminOrderDto {
  id: string
  number: string
  status: OrderStatus
  createdAt: string
  paidAt?: string | null
  lines: AdminOrderLineDto[]
  /** The amounts are absent for front desk (#9107). */
  itemsCents?: number | null
  deliveryCents?: number | null
  totalCents?: number | null
  currency: string
  /** Absent for a merch sale at the front desk (`channel` `POS`). */
  email?: string | null
  /** Absent for a merch sale at the front desk (`channel` `POS`). */
  address?: DeliveryAddressDto | null
  paymentStatus?: OrderPaymentStatus | null
  /** Stripe has the payment but no webhook confirmed it: resolve it by hand. */
  paymentUnconfirmed: boolean
  refund?: AdminOrderRefundDto | null
  dispatch?: OrderDispatchDto | null
  /** Set once the account it belonged to was deleted: it belongs to no account and is still fulfilled (#7023, #7025). */
  releasedAt?: string | null
  /** The connected Stripe account it was paid into; absent for the platform's own account (spec 007 slice 6). */
  stripeAccount?: string | null
  /** The platform fee taken on the payment, in cents; 0 while the rate is 0%. */
  applicationFeeCents?: number | null
  /** `POS` for merch sold at the front desk (spec 010 slice S9): handed over, refunded through the gym's billing. */
  channel?: OrderChannel
}

export type OrderChannel = 'ONLINE' | 'POS'

export interface DispatchCommand {
  trackingReference?: string | null
}

export interface RefundCommand {
  /** Required to refund an order whose goods already left. */
  confirmDispatched: boolean
}

export interface ShopSettingsDto {
  deliveryFeeCents: number
  version: number
}

export interface ShopSettingsCommand {
  deliveryFeeCents: number
  version: number
}

export const ORDER_STATUSES: readonly OrderStatus[] = [
  'AWAITING_PAYMENT',
  'CONFIRMED',
  'DISPATCHED',
  'REFUNDED',
  'EXPIRED',
]

export interface ShopDeliveryDto {
  deliveryFeeCents: number
  currency: string
  countries: string[]
}

/** One line listed in a 409 basket-changed problem. */
export interface BasketChangeDto {
  productId: string
  sizeId: SizeId
  reason: BasketChangeReason
  nowAvailable?: number | null
  nowPriceCents?: number | null
}

/** The periods the organiser's dashboard covers, in Irish days ending today (#6022). */
export const DASHBOARD_PERIODS = [
  'TODAY',
  'LAST_7_DAYS',
  'LAST_30_DAYS',
  'THIS_YEAR',
  'CUSTOM',
] as const
export type DashboardPeriod = (typeof DASHBOARD_PERIODS)[number]

/** Units of one size sold in the period, and the money they took (#6023). */
export interface DashboardSizeDto {
  sizeId: SizeId
  units: number
  cents: number
}

/** One product's sales in the period, sizes in size order (#6023). */
export interface DashboardProductDto {
  productId: string
  name: string
  kind: ProductKind
  units: number
  cents: number
  bySize: DashboardSizeDto[]
}

/** What is left to sell of one product size now (#6024). */
export interface DashboardStockDto {
  productId: string
  name: string
  sizeId: SizeId
  available: number
  low: boolean
  soldOut: boolean
}

/**
 * Sales and refunds in one currency. A period that took more than one currency has one of these per currency (#9113).
 */
export interface DashboardCurrencyDto {
  currency: string
  orders: number
  /** Delivery included. */
  takenCents: number
  refundedCents: number
  netCents: number
  /** Best sellers first, in this currency only. */
  byProduct: DashboardProductDto[]
}

/** `GET /order/admin/dashboard`: sales and refunds in a period, and the stock left (User Story 6). */
export interface DashboardDto {
  period: DashboardPeriod
  /** The first Irish day, YYYY-MM-DD. */
  from: string
  /** The last Irish day, included. */
  to: string
  orders: number
  /** Delivery included. Repeats the only `byCurrency` entry. Zero when more than one currency was taken. */
  takenCents: number
  refundedCents: number
  netCents: number
  currency: string
  lowStockLevel: number
  /** Best sellers first. Empty when more than one currency was taken. */
  byProduct: DashboardProductDto[]
  /** By product name, then size. */
  stock: DashboardStockDto[]
  /** One entry per currency. Absent only on a response that predates the split. */
  byCurrency?: DashboardCurrencyDto[]
}

/** What the shop has waiting for the organiser (#8003). */
export interface OrderAdminSummaryDto {
  /** Paid orders not yet dispatched. */
  awaitingDispatch: number
  /** Refunds pending or failed. */
  unsettledRefunds: number
}

/** The refund states the overview counts as still to settle, and the order list filters to (#8003). */
export const UNSETTLED_REFUND_STATUSES: readonly OrderRefundStatus[] = [
  'PENDING',
  'FAILED',
]
