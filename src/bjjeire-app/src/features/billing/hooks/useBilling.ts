import {
  useMutation,
  useQuery,
  useQueryClient,
  type UseMutationResult,
  type UseQueryResult,
} from '@tanstack/react-query'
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
import {
  createDiscount,
  getBillingHistory,
  getBillingSettings,
  getDiscounts,
  getMyBilling,
  getPublicPlans,
  join,
  payInvoice,
  refundPayment,
  saveBillingSettings,
  startPaymentMethodUpdate,
} from '../api/billing-api'
import {
  BILLING_DISCOUNTS_KEY,
  BILLING_HISTORY_KEY,
  BILLING_SETTINGS_KEY,
  MY_BILLING_KEY,
  PUBLIC_PLANS_KEY,
} from '../api/query-keys'

export function useBillingHistory(
  memberId: string,
  enabled: boolean
): UseQueryResult<BillingHistoryDto> {
  return useQuery({
    queryKey: [...BILLING_HISTORY_KEY, memberId],
    queryFn: () => getBillingHistory(memberId),
    enabled,
    retry: false,
  })
}

export function useRefund(
  memberId: string
): UseMutationResult<
  BillingRefundDto,
  Error,
  { paymentId: string; command: BillingRefundCommand }
> {
  const client = useQueryClient()
  return useMutation({
    mutationFn: ({ paymentId, command }) => refundPayment(paymentId, command),
    onSuccess: () =>
      client.invalidateQueries({
        queryKey: [...BILLING_HISTORY_KEY, memberId],
      }),
  })
}

export function useDiscounts(enabled: boolean): UseQueryResult<DiscountDto[]> {
  return useQuery({
    queryKey: BILLING_DISCOUNTS_KEY,
    queryFn: getDiscounts,
    enabled,
    retry: false,
  })
}

export function useCreateDiscount(): UseMutationResult<
  DiscountDto,
  Error,
  SaveDiscountCommand
> {
  const client = useQueryClient()
  return useMutation({
    mutationFn: createDiscount,
    onSuccess: () =>
      client.invalidateQueries({ queryKey: BILLING_DISCOUNTS_KEY }),
  })
}

export function useBillingSettings(
  locationId: string,
  enabled: boolean
): UseQueryResult<BillingSettingsDto> {
  return useQuery({
    queryKey: [...BILLING_SETTINGS_KEY, locationId],
    queryFn: () => getBillingSettings(locationId),
    enabled: enabled && locationId !== '',
    retry: false,
  })
}

export function useSaveBillingSettings(
  locationId: string
): UseMutationResult<BillingSettingsDto, Error, SaveBillingSettingsCommand> {
  const client = useQueryClient()
  return useMutation({
    mutationFn: command => saveBillingSettings(locationId, command),
    onSuccess: saved =>
      client.setQueryData([...BILLING_SETTINGS_KEY, locationId], saved),
  })
}

export function useMyBilling(): UseQueryResult<MyBillingDto> {
  return useQuery({
    queryKey: MY_BILLING_KEY,
    queryFn: getMyBilling,
    retry: false,
  })
}

export function useStartPaymentMethodUpdate(): UseMutationResult<
  HostedPageDto,
  Error,
  void
> {
  return useMutation({ mutationFn: () => startPaymentMethodUpdate() })
}

export function usePayInvoice(): UseMutationResult<
  HostedPageDto,
  Error,
  string
> {
  return useMutation({ mutationFn: payInvoice })
}

export function usePublicPlans(): UseQueryResult<
  PaginatedResponse<PublicPlanDto>
> {
  return useQuery({
    queryKey: PUBLIC_PLANS_KEY,
    queryFn: getPublicPlans,
    retry: false,
  })
}

export function useJoin(): UseMutationResult<
  JoinResultDto,
  Error,
  JoinCommand
> {
  return useMutation({ mutationFn: join })
}
