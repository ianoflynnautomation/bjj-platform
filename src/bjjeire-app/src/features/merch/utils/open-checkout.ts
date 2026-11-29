/**
 * The checkout this tab started and has not finished paying (research R5). With
 * no order key, this is how the basket offers the same Stripe page again while
 * its hold lasts. Session storage only: it leaves with the tab.
 */
export interface OpenCheckout {
  orderNumber: string
  checkoutUrl: string
  holdExpiresAt: string
}

export const OPEN_CHECKOUT_STORAGE_KEY = 'bjjeire-open-checkout'

export function rememberOpenCheckout(checkout: OpenCheckout): void {
  sessionStorage.setItem(OPEN_CHECKOUT_STORAGE_KEY, JSON.stringify(checkout))
}

export function forgetOpenCheckout(): void {
  sessionStorage.removeItem(OPEN_CHECKOUT_STORAGE_KEY)
}

/** The open checkout while its hold lasts at `now`, or null. A lapsed one is forgotten. */
export function readOpenCheckout(now: number): OpenCheckout | null {
  const stored = sessionStorage.getItem(OPEN_CHECKOUT_STORAGE_KEY)
  if (stored === null) {
    return null
  }
  try {
    const checkout = JSON.parse(stored) as OpenCheckout
    if (
      typeof checkout.checkoutUrl === 'string' &&
      typeof checkout.orderNumber === 'string' &&
      Date.parse(checkout.holdExpiresAt) > now
    ) {
      return checkout
    }
  } catch {
    // A value this code did not write: drop it.
  }
  forgetOpenCheckout()
  return null
}

/** How often, and how many times, the return page asks after Stripe (#7011). */
export const POLL_INTERVAL_MS = 2_000
export const MAX_POLLS = 30
