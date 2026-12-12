/** Stripe hosted Checkout's origin (ADR-0013). Nothing else is ever navigated to from an API value. */
const CHECKOUT_ORIGIN = 'https://checkout.stripe.com'

export function isStripeCheckoutUrl(value: string): boolean {
  try {
    return new URL(value).origin === CHECKOUT_ORIGIN
  } catch {
    return false
  }
}

/** Stripe Connect onboarding's origin (spec 007 slice 6, research R10). */
const CONNECT_ORIGIN = 'https://connect.stripe.com'

export function isStripeOnboardingUrl(value: string): boolean {
  try {
    return new URL(value).origin === CONNECT_ORIGIN
  } catch {
    return false
  }
}

/**
 * Leaves the site for Stripe's account onboarding, the same way as checkout:
 * any address that is not Stripe Connect's is refused (#9120).
 *
 * @returns false when the address is not a Stripe Connect page
 */
export function goToStripeOnboarding(url: string): boolean {
  if (!isStripeOnboardingUrl(url)) {
    return false
  }
  window.location.assign(url)
  return true
}

/**
 * Leaves the site for Stripe's payment page. A full page load, not a router
 * navigation, because Checkout is another origin; any other address is
 * refused so an API value can never send the competitor or shopper
 * elsewhere. Used by sign-ups and the shop (ADR-0013, ADR-0016).
 *
 * @returns false when the address is not a Stripe Checkout page
 */
export function goToCheckout(url: string): boolean {
  if (!isStripeCheckoutUrl(url)) {
    return false
  }
  window.location.assign(url)
  return true
}
