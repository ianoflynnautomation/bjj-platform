import { useQuery, type UseQueryResult } from '@tanstack/react-query'
import type { PaymentSettingsDto } from '@/types/organisation'
import { getPaymentSettings } from '../api/organisation-api'
import { PAYMENTS_KEY } from '../api/query-keys'

/** The organisation's payment accounts, for the owner's payments page (#9120). */
export function usePaymentSettings(): UseQueryResult<PaymentSettingsDto> {
  return useQuery({
    queryKey: PAYMENTS_KEY,
    queryFn: getPaymentSettings,
    retry: false,
  })
}
