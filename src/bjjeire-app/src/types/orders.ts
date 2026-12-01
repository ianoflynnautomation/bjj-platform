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
  amountCents: number
  attempts: number
  requestedAt?: string | null
  completedAt?: string | null
  failureReason?: string | null
}

/** An order as the organiser fulfils it (#6018). Never the guest's access key. */
export interface AdminOrderDto {
  id: string
  number: string
  status: OrderStatus
  createdAt: string
  paidAt?: string | null
  lines: OrderLineDto[]
  itemsCents: number
  deliveryCents: number
  totalCents: number
  currency: string
  email: string
  address: DeliveryAddressDto
  paymentStatus?: OrderPaymentStatus | null
  /** Stripe has the payment but no webhook confirmed it: resolve it by hand. */
  paymentUnconfirmed: boolean
  refund?: AdminOrderRefundDto | null
  dispatch?: OrderDispatchDto | null
}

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
