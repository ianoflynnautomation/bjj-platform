import type { ComponentType, JSX, SVGProps } from 'react'
import { cn } from '@/lib/cn'

interface CardMediaProps {
  src?: string | null
  alt: string
  /** Outline icon shown, decorative, when there is no image. */
  icon: ComponentType<SVGProps<SVGSVGElement>>
  imageTestId: string
  placeholderTestId: string
  className?: string
}

/**
 * A card's header image (#9198). The whole image shows on the theme's muted
 * surface; with no image a neutral placeholder in theme colours holds its
 * place, so no organisation's identity is ever built in and nothing glares in dark mode.
 */
export const CardMedia = function CardMedia({
  src,
  alt,
  icon: Icon,
  imageTestId,
  placeholderTestId,
  className,
}: CardMediaProps): JSX.Element {
  return (
    <header
      className={cn('h-40 w-full overflow-hidden bg-muted sm:h-48', className)}
    >
      {src ? (
        // object-contain: a photo or a logo is never cropped (the lesson of #3006).
        <img
          src={src}
          alt={alt}
          className="h-full w-full object-contain"
          loading="lazy"
          decoding="async"
          data-testid={imageTestId}
        />
      ) : (
        <div
          className="flex h-full w-full items-center justify-center bg-muted"
          aria-hidden="true"
          data-testid={placeholderTestId}
        >
          <Icon className="h-10 w-10 text-fg-subtle" strokeWidth={1.25} />
        </div>
      )}
    </header>
  )
}
