import { screen, waitFor } from '@testing-library/react'
import { beforeEach, describe, expect, it } from 'vitest'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { CheckoutCompleteTestIds } from '@/constants/merchDataTestIds'
import {
  renderShopRoute,
  seedCheckoutStatus,
} from '@/features/merch/testing/order-test-helpers'
import { addToBasket, readBasket } from '@/features/merch/utils/basket'
import {
  OPEN_CHECKOUT_STORAGE_KEY,
  rememberOpenCheckout,
} from '@/features/merch/utils/open-checkout'
import { createCheckoutStatus } from '@/testing/factories/order.factory'

const { checkoutComplete: copy } = uiContent.merch
const SESSION = 'cs_test_return_1'

// ds-allow-hardcode:start: an issue number, not a colour
describe('CheckoutCompletePage (#7011)', () => {
  // ds-allow-hardcode:end
  beforeEach(() => {
    localStorage.clear()
    sessionStorage.clear()
  })

  it('given a paid checkout, when Stripe returns the shopper, then they see the order number and that payment is confirmed, with nothing personal, and a way to view the order', async () => {
    seedCheckoutStatus(
      SESSION,
      createCheckoutStatus({ paymentState: 'CONFIRMED' })
    )
    renderShopRoute(paths.checkoutComplete.getHref(SESSION))

    expect(
      await screen.findByTestId(CheckoutCompleteTestIds.NUMBER)
    ).toHaveTextContent('BJE-20261123-ABCDEF')
    expect(screen.getByTestId(CheckoutCompleteTestIds.STATE)).toHaveTextContent(
      copy.states.CONFIRMED
    )
    expect(
      screen.getByTestId(CheckoutCompleteTestIds.VIEW_ORDER)
    ).toHaveAttribute('href', paths.accountOrders.getHref())
    expect(screen.getByText(copy.viewOrderHint)).toBeInTheDocument()
    // No items, address, name or email (FR-014a).
    expect(
      screen.getByTestId(CheckoutCompleteTestIds.ROOT)
    ).not.toHaveTextContent('@')
  })

  it('given the payment is still being confirmed, when the page opens, then it asks again until it is confirmed and then empties the basket', async () => {
    addToBasket('0000000000000000000000a1', 'M', 1, 5)
    rememberOpenCheckout({
      orderNumber: 'BJE-20261123-ABCDEF',
      checkoutUrl: 'https://checkout.stripe.com/c/pay/cs_test_return_1',
      holdExpiresAt: new Date(Date.now() + 600_000).toISOString(),
    })
    const status = seedCheckoutStatus(
      SESSION,
      createCheckoutStatus({ paymentState: 'AWAITING_PAYMENT' }),
      createCheckoutStatus({ paymentState: 'CONFIRMED' })
    )
    renderShopRoute(paths.checkoutComplete.getHref(SESSION))

    expect(
      await screen.findByTestId(CheckoutCompleteTestIds.STATE)
    ).toHaveTextContent(copy.states.AWAITING_PAYMENT)
    await waitFor(
      () =>
        expect(
          screen.getByTestId(CheckoutCompleteTestIds.STATE)
        ).toHaveTextContent(copy.states.CONFIRMED),
      { timeout: 5000 }
    )
    expect(status.reads()).toBeGreaterThanOrEqual(2)
    await waitFor(() => expect(readBasket()).toEqual([]))
    expect(sessionStorage.getItem(OPEN_CHECKOUT_STORAGE_KEY)).toBeNull()
  })

  it('given an unpaid checkout, when the page opens, then it says nothing was charged and leads back to the basket', async () => {
    seedCheckoutStatus(
      SESSION,
      createCheckoutStatus({ paymentState: 'NOT_PAID' })
    )
    renderShopRoute(paths.checkoutComplete.getHref(SESSION))

    expect(
      await screen.findByTestId(CheckoutCompleteTestIds.STATE)
    ).toHaveTextContent(copy.states.NOT_PAID)
    expect(
      screen.getByRole('link', { name: copy.backToBasket })
    ).toHaveAttribute('href', paths.basket.getHref())
    expect(
      screen.queryByTestId(CheckoutCompleteTestIds.VIEW_ORDER)
    ).not.toBeInTheDocument()
  })

  it('given an unknown or missing session, when the page opens, then it says a receipt is on its way if they paid', async () => {
    seedCheckoutStatus('cs_test_other', createCheckoutStatus())
    renderShopRoute(paths.checkoutComplete.getHref(SESSION))

    expect(
      await screen.findByTestId(CheckoutCompleteTestIds.NOT_FOUND)
    ).toHaveTextContent(copy.notFound)
  })
})
