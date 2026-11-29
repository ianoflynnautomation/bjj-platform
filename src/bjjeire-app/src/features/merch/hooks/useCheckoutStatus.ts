import { useQuery, useQueryClient } from '@tanstack/react-query'
import { isAxiosError } from 'axios'
import type { CheckoutStatusDto } from '@/types/orders'
import { getCheckoutStatus } from '../api/orders'
import { MAX_POLLS, POLL_INTERVAL_MS } from '../utils/open-checkout'

export interface UseCheckoutStatusResult {
  status: CheckoutStatusDto | undefined
  isLoading: boolean
  /** No session in the address, an unknown one, or one older than 24 hours. */
  isNotFound: boolean
  /** Still awaiting payment after every poll. */
  gaveUpPolling: boolean
  isError: boolean
}

/**
 * The return page's view of a checkout, by the Stripe session id in its address
 * (#7011). It asks again every 2 seconds, up to 30 times, until the webhook
 * confirms the payment.
 */
export function useCheckoutStatus(
  session: string | null
): UseCheckoutStatusResult {
  const queryClient = useQueryClient()
  const queryKey = ['merch', 'checkout-status', session]
  // dataUpdatedAt is read so each poll re-renders, even when the state is unchanged.
  const { data, isLoading, error, dataUpdatedAt, isError } =
    useQuery<CheckoutStatusDto>({
      queryKey,
      queryFn: () => getCheckoutStatus(session ?? ''),
      enabled: session !== null && session !== '',
      retry: false,
      refetchInterval: query =>
        query.state.data?.paymentState === 'AWAITING_PAYMENT' &&
        query.state.dataUpdateCount < MAX_POLLS
          ? POLL_INTERVAL_MS
          : false,
    })
  const notFound = isAxiosError(error) && error.response?.status === 404
  const reads =
    dataUpdatedAt > 0
      ? (queryClient.getQueryState(queryKey)?.dataUpdateCount ?? 0)
      : 0
  return {
    status: data,
    isLoading: isLoading && session !== null && session !== '',
    isNotFound: session === null || session === '' || notFound,
    gaveUpPolling:
      data?.paymentState === 'AWAITING_PAYMENT' && reads >= MAX_POLLS,
    isError: isError && !notFound,
  }
}
