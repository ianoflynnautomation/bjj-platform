import { API_RESOURCE_ROUTES } from '@/config/api-routes'
import { api } from '@/lib/api-client'
import type {
  BillingHistoryDto,
  BillingRefundCommand,
  BillingRefundDto,
  BillingSettingsDto,
  DiscountDto,
  HostedPageDto,
  JoinCommand,
  JoinResultDto,
  MyBillingDto,
  PublicPlanDto,
  SaveBillingSettingsCommand,
  SaveDiscountCommand,
} from '@/types/billing'
import type { PaginatedResponse } from '@/types/common'

const admin = API_RESOURCE_ROUTES.billingAdmin
const me = API_RESOURCE_ROUTES.meBilling

export const getBillingHistory = (
  memberId: string
): Promise<BillingHistoryDto> =>
  api.get(`${admin}/member/${encodeURIComponent(memberId)}`)

export const refundPayment = (
  paymentId: string,
  command: BillingRefundCommand
): Promise<BillingRefundDto> =>
  api.post(`${admin}/payment/${encodeURIComponent(paymentId)}/refund`, command)

export const getDiscounts = (): Promise<DiscountDto[]> =>
  api.get(`${admin}/discount`)

export const createDiscount = (
  command: SaveDiscountCommand
): Promise<DiscountDto> => api.post(`${admin}/discount`, command)

export const getBillingSettings = (
  locationId: string
): Promise<BillingSettingsDto> =>
  api.get(`${admin}/settings/${encodeURIComponent(locationId)}`)

export const saveBillingSettings = (
  locationId: string,
  command: SaveBillingSettingsCommand
): Promise<BillingSettingsDto> =>
  api.put(`${admin}/settings/${encodeURIComponent(locationId)}`, command)

export const getMyBilling = (): Promise<MyBillingDto> => api.get(me)

export const startPaymentMethodUpdate = (): Promise<HostedPageDto> =>
  api.post(`${me}/payment-method`, {})

export const payInvoice = (invoiceId: string): Promise<HostedPageDto> =>
  api.post(`${me}/invoice/${encodeURIComponent(invoiceId)}/pay`, {})

/** Plans on sale, for the public join page. */
export const getPublicPlans = (): Promise<PaginatedResponse<PublicPlanDto>> =>
  api.get(API_RESOURCE_ROUTES.membershipPlans, {
    params: { page: 1, pageSize: 100 },
  })

export const join = (command: JoinCommand): Promise<JoinResultDto> =>
  api.post(API_RESOURCE_ROUTES.join, command)
