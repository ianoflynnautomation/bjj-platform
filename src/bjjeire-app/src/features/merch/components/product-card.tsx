import type { JSX } from 'react'
import { Link } from 'react-router'
import { Badge } from '@/components/ui/badge/badge'
import { ShoppingBagIcon } from '@heroicons/react/24/outline'
import { Card, CardContent } from '@/components/ui/card/card'
import { CardMedia } from '@/components/ui/card/card-media'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import {
  MerchCardTestIds,
  MerchFeaturedTestIds,
} from '@/constants/merchDataTestIds'
import { buttonVariants } from '@/lib/button-variants'
import { cardLinkClass } from '@/lib/card-action-variants'
import { cn } from '@/lib/cn'
import type { ProductSummaryDto } from '@/types/products'
import { formatPrice, productPhotoUrl } from '../utils/merch-format'

const { card, kinds } = uiContent.merch

interface ProductCardProps {
  product: ProductSummaryDto
  dataTestId?: string
}

export const ProductCard = function ProductCard({
  product,
  dataTestId = MerchFeaturedTestIds.CARD,
}: ProductCardProps): JSX.Element {
  const headingId = `merch-card-heading-${product.id}`

  return (
    <Card
      className="relative isolate focus-within:ring-2 focus-within:ring-accent/60"
      data-testid={dataTestId}
      aria-labelledby={headingId}
    >
      <CardMedia
        src={product.photo ? productPhotoUrl(product.photo) : null}
        alt={product.name}
        icon={ShoppingBagIcon}
        imageTestId={MerchCardTestIds.IMAGE}
        placeholderTestId={MerchCardTestIds.PLACEHOLDER}
      />

      <CardContent>
        <div className="mb-3 flex flex-wrap items-start justify-between gap-2">
          <h3
            id={headingId}
            className="text-base font-bold leading-snug text-fg"
            data-testid={MerchCardTestIds.NAME}
          >
            {product.name}
          </h3>
          {product.soldOut && (
            <Badge
              text={card.outOfStock}
              colorScheme="slate"
              data-testid={MerchCardTestIds.OUT_OF_STOCK}
            />
          )}
        </div>

        <dl className="mb-4 space-y-1.5 text-sm text-fg-subtle">
          <div className="flex items-center gap-1.5">
            <dt className="sr-only">{card.kindLabel}</dt>
            <dd data-testid={MerchCardTestIds.KIND}>{kinds[product.kind]}</dd>
          </div>
          <div className="flex items-center gap-1.5">
            <dt className="sr-only">{card.priceLabel}</dt>
            <dd
              className="text-base font-semibold text-fg"
              data-testid={MerchCardTestIds.PRICE}
            >
              {formatPrice(product.priceCents, product.currency)}
            </dd>
          </div>
        </dl>

        <Link
          to={paths.product.getHref(product.slug)}
          aria-label={`${card.viewButton}: ${product.name}`}
          className={cn(buttonVariants({ variant: 'outline' }), cardLinkClass)}
          data-testid={MerchCardTestIds.LINK}
        >
          {card.viewButton}
        </Link>
      </CardContent>
    </Card>
  )
}
