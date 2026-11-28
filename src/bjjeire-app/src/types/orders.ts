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

export interface OrderCheckoutDto {
  orderId: string
  /** Returned once, when the order is made. */
  orderKey?: string | null
  checkoutUrl: string
  holdExpiresAt: string
  totalCents: number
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

export interface OrderDto {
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
