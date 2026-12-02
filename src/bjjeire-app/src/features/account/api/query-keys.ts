/**
 * Everything cached for the signed-in account holder, removed on sign-out and
 * after deletion: every key that holds their data must start with it, or the
 * next person to sign in on this page sees it (#7018, FR-013).
 */
export const ACCOUNT_KEY = ['competitor'] as const
export const OWN_PROFILE_KEY = [...ACCOUNT_KEY, 'profile'] as const
export const OWN_HISTORY_KEY = [...ACCOUNT_KEY, 'history'] as const
export const OWN_ORDERS_KEY = [...ACCOUNT_KEY, 'orders'] as const
export const CHECKOUT_ACCOUNT_KEY = [...ACCOUNT_KEY, 'checkout'] as const
export const DIRECTORY_GYMS_KEY = ['directory-gyms'] as const
