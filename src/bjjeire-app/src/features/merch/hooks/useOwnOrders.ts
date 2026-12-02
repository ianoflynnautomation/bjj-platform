import {
  useMutation,
  useQuery,
  type UseQueryResult,
} from '@tanstack/react-query'
import { useState } from 'react'
import { uiContent } from '@/config/ui-content'
import { OWN_ORDERS_KEY } from '@/features/account/api/query-keys'
import { goToCheckout } from '@/lib/checkout-redirect'
import type { AccountOrderDto, AccountOrderSummaryDto } from '@/types/orders'
import { getOwnOrder, getOwnOrders, resumeOwnCheckout } from '../api/orders'
import { orderProblem, problemMessage } from '../utils/order-problem'

const { order: copy } = uiContent.merch

/** Every order linked to the signed-in holder, newest first (#7008). */
export function useOwnOrders(): UseQueryResult<AccountOrderSummaryDto[]> {
  return useQuery({
    queryKey: OWN_ORDERS_KEY,
    queryFn: () => getOwnOrders(),
  })
}

/** One order linked to the account; a 404 means it is not in this account (#7010). */
export function useOwnOrder(id: string): UseQueryResult<AccountOrderDto> {
  return useQuery({
    queryKey: [...OWN_ORDERS_KEY, id],
    queryFn: () => getOwnOrder(id),
    enabled: /^[0-9a-f]{24}$/u.test(id),
    retry: false,
  })
}

/** Goes back to an order's open Stripe page while its hold lasts (#7008). */
export function useResumeOwnCheckout(): {
  resume: (id: string) => void
  isPending: boolean
  error: string | null
} {
  const [error, setError] = useState<string | null>(null)
  const mutation = useMutation({
    mutationFn: (id: string) => resumeOwnCheckout(id),
    onSuccess: checkout => {
      if (!goToCheckout(checkout.checkoutUrl)) {
        setError(copy.problems.fallback)
      }
    },
    onError: failure => {
      setError(problemMessage(copy.problems, orderProblem(failure).type))
    },
  })
  return {
    resume: (id: string): void => {
      setError(null)
      mutation.mutate(id)
    },
    isPending: mutation.isPending || (mutation.isSuccess && error === null),
    error,
  }
}
