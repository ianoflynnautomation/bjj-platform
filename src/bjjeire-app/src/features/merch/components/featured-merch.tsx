import type { CSSProperties, JSX } from 'react'
import { uiContent } from '@/config/ui-content'
import { cardGridClass } from '@/lib/card-action-variants'
import { MerchFeaturedTestIds } from '@/constants/merchDataTestIds'
import { useMerchProducts } from '../hooks/useMerchProducts'
import { ProductCard } from './product-card'

const { section } = uiContent.merch

/**
 * This organisation's own merch, the whole of Shop (#6001, #9007).
 * Renders nothing while loading, on error or when no product is published
 * (#6003): there is no placeholder.
 */
export const FeaturedMerch = function FeaturedMerch(): JSX.Element | null {
  const products = useMerchProducts()
  if (products.length === 0) {
    return null
  }

  return (
    <section
      className="mb-8"
      aria-labelledby="featured-merch-heading"
      data-testid={MerchFeaturedTestIds.SECTION}
    >
      <h2
        id="featured-merch-heading"
        className="display-expanded text-xl font-bold text-fg"
      >
        {section.title}
      </h2>
      <p className="mb-4 text-sm text-fg-subtle">{section.intro}</p>
      <ul
        className={cardGridClass}
        aria-label={section.ariaLabel}
        data-testid={MerchFeaturedTestIds.LIST}
      >
        {products.map((product, index) => (
          <li
            key={product.id}
            className="animate-rise"
            style={{ '--i': index } as CSSProperties}
          >
            <ProductCard product={product} />
          </li>
        ))}
      </ul>
    </section>
  )
}
