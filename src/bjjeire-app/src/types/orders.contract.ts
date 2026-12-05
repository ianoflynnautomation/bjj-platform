import type { components } from '@/types/generated/api'
import type {
  AdminOrderDto,
  AdminOrderRefundDto,
  DashboardCurrencyDto,
  DashboardDto,
  DashboardPeriod,
  DashboardProductDto,
  DashboardSizeDto,
  DashboardStockDto,
  OrderAdminSummaryDto,
  CreateOrderCommand,
  DeliveryAddressDto,
  DispatchCommand,
  RefundCommand,
  ShopSettingsCommand,
  ShopSettingsDto,
  OrderCheckoutDto,
  OrderDispatchDto,
  AccountOrderDto,
  AccountOrderSummaryDto,
  CheckoutStatusDto,
  OrderLineCommand,
  OrderLineDto,
  ShopDeliveryDto,
} from '@/types/orders'

type Schemas = components['schemas']

// Exclude, not a mapped `true | never`: a key the SPA invents must fail the build.
type KeysArePublished<Frontend, Api> =
  Exclude<keyof Frontend, keyof Api> extends never ? true : never

type CreateKeys = KeysArePublished<
  CreateOrderCommand,
  Schemas['CreateOrderCommand']
>
type LineCommandKeys = KeysArePublished<
  OrderLineCommand,
  Schemas['OrderLineCommand']
>
type AddressKeys = KeysArePublished<
  DeliveryAddressDto,
  Schemas['DeliveryAddressDto']
>
type CheckoutKeys = KeysArePublished<
  OrderCheckoutDto,
  Schemas['OrderCheckoutDto']
>
type OrderKeys = KeysArePublished<AccountOrderDto, Schemas['AccountOrderDto']>
type SummaryKeys = KeysArePublished<
  AccountOrderSummaryDto,
  Schemas['AccountOrderSummaryDto']
>
type CheckoutStatusKeys = KeysArePublished<
  CheckoutStatusDto,
  Schemas['CheckoutStatusDto']
>
type PaymentStateValues =
  CheckoutStatusDto['paymentState'] extends NonNullable<
    Schemas['CheckoutStatusDto']['paymentState']
  >
    ? true
    : never
type LineKeys = KeysArePublished<OrderLineDto, Schemas['OrderLineDto']>
type DispatchKeys = KeysArePublished<
  OrderDispatchDto,
  Schemas['OrderDispatchDto']
>
type DeliveryKeys = KeysArePublished<
  ShopDeliveryDto,
  Schemas['ShopDeliveryDto']
>
type StatusValues =
  AccountOrderDto['status'] extends NonNullable<
    Schemas['AccountOrderDto']['status']
  >
    ? true
    : never
type RefundValues =
  NonNullable<AccountOrderDto['refundStatus']> extends NonNullable<
    Schemas['AccountOrderDto']['refundStatus']
  >
    ? true
    : never

// The organiser's side (User Story 5).
type AdminOrderKeys = KeysArePublished<AdminOrderDto, Schemas['AdminOrderDto']>
type OrderSummaryKeys = KeysArePublished<
  OrderAdminSummaryDto,
  Schemas['OrderAdminSummaryDto']
>
type AdminRefundKeys = KeysArePublished<
  AdminOrderRefundDto,
  Schemas['AdminOrderRefundDto']
>
type DispatchCommandKeys = KeysArePublished<
  DispatchCommand,
  Schemas['DispatchCommand']
>
type RefundCommandKeys = KeysArePublished<
  RefundCommand,
  Schemas['RefundCommand']
>
type SettingsKeys = KeysArePublished<
  ShopSettingsDto,
  Schemas['ShopSettingsDto']
>
type SettingsCommandKeys = KeysArePublished<
  ShopSettingsCommand,
  Schemas['ShopSettingsCommand']
>
type AdminStatusValues =
  AdminOrderDto['status'] extends NonNullable<
    Schemas['AdminOrderDto']['status']
  >
    ? true
    : never
type AdminRefundValues =
  AdminOrderRefundDto['status'] extends NonNullable<
    Schemas['AdminOrderRefundDto']['status']
  >
    ? true
    : never

// The dashboard (User Story 6).
type DashboardKeys = KeysArePublished<DashboardDto, Schemas['DashboardDto']>
type DashboardCurrencyKeys = KeysArePublished<
  DashboardCurrencyDto,
  Schemas['DashboardCurrencyDto']
>
type DashboardProductKeys = KeysArePublished<
  DashboardProductDto,
  Schemas['DashboardProductDto']
>
type DashboardSizeKeys = KeysArePublished<
  DashboardSizeDto,
  Schemas['DashboardSizeDto']
>
type DashboardStockKeys = KeysArePublished<
  DashboardStockDto,
  Schemas['DashboardStockDto']
>
type DashboardPeriodValues =
  DashboardPeriod extends NonNullable<Schemas['DashboardDto']['period']>
    ? true
    : never

// Separate checks. An intersection of `true` is redundant, and the lint fixer deletes it.
export const ordersDashboardContractOk = [
  true satisfies DashboardKeys,
  true satisfies DashboardCurrencyKeys,
  true satisfies DashboardProductKeys,
  true satisfies DashboardSizeKeys,
  true satisfies DashboardStockKeys,
  true satisfies DashboardPeriodValues,
]

export const ordersAdminContractOk = [
  true satisfies AdminOrderKeys,
  true satisfies OrderSummaryKeys,
  true satisfies AdminRefundKeys,
  true satisfies DispatchCommandKeys,
  true satisfies RefundCommandKeys,
  true satisfies SettingsKeys,
  true satisfies SettingsCommandKeys,
  true satisfies AdminStatusValues,
  true satisfies AdminRefundValues,
]

export const ordersContractOk = [
  true satisfies CreateKeys,
  true satisfies LineCommandKeys,
  true satisfies AddressKeys,
  true satisfies CheckoutKeys,
  true satisfies OrderKeys,
  true satisfies SummaryKeys,
  true satisfies CheckoutStatusKeys,
  true satisfies PaymentStateValues,
  true satisfies LineKeys,
  true satisfies DispatchKeys,
  true satisfies DeliveryKeys,
  true satisfies StatusValues,
  true satisfies RefundValues,
]
