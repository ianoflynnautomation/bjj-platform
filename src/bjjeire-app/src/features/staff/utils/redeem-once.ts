import { redeemSignInLink } from '@/lib/staff-auth'
import { logger } from '@/lib/logger'

// A link works once (#9101). Rendering twice, as development mode does, must
// not spend it twice, so each token is redeemed at most once per page load.
const redemptions = new Map<string, Promise<boolean>>()
const NO_LINK = Promise.resolve(false)

/** Redeems this link once, and gives the same answer to every later render. */
export function redeemOnce(token: string): Promise<boolean> {
  if (token === '') {
    return NO_LINK
  }
  let redemption = redemptions.get(token)
  if (redemption === undefined) {
    redemption = redeemSignInLink(token).catch((error: unknown) => {
      logger.warn('Staff link could not be redeemed', error)
      return false
    })
    redemptions.set(token, redemption)
  }
  return redemption
}

/** Forgets every redemption. Tests call it between cases. */
export function resetRedemptionsForTests(): void {
  redemptions.clear()
}
