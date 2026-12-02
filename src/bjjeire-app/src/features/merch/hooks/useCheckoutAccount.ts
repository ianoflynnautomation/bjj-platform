import { useQuery } from '@tanstack/react-query'
import { getOwnProfile } from '@/features/account/api/account-api'
import { CHECKOUT_ACCOUNT_KEY } from '@/features/account/api/query-keys'

/** Who is checking out when someone is signed in: their name and verified email (#7006). */
export interface CheckoutAccount {
  name: string
  email: string
  /**
   * False before the holder's first save: the API then has no account to keep
   * the order in, though it still sends it to the sign-in email (#7007).
   */
  saved: boolean
}

/**
 * The signed-in account holder's details for checkout, or null for a guest.
 * A sign-in that cannot be read checks out as a guest: checkout never needs an
 * account (#7011, FR-010).
 */
export function useCheckoutAccount(): {
  account: CheckoutAccount | null
  isLoading: boolean
} {
  const { data, isLoading } = useQuery({
    queryKey: CHECKOUT_ACCOUNT_KEY,
    queryFn: async (): Promise<CheckoutAccount | null> => {
      try {
        const { hasAccountSession } = await import('@/lib/account-auth')
        if (!(await hasAccountSession())) {
          return null
        }
        const own = await getOwnProfile()
        if (!own.email) {
          return null
        }
        return {
          name: [own.firstName, own.lastName].filter(Boolean).join(' '),
          email: own.email,
          saved: own.saved,
        }
      } catch {
        return null
      }
    },
    retry: false,
    staleTime: Infinity,
  })
  return { account: data ?? null, isLoading }
}
