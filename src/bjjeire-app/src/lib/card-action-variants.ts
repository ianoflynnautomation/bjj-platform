import { cva } from 'class-variance-authority'

export const cardActionVariants = cva(
  'inline-flex min-h-11 w-full items-center justify-center gap-x-2 rounded-lg px-3.5 py-2.5 text-sm font-semibold transition-colors duration-150',
  {
    variants: {
      variant: {
        primary:
          'bg-accent text-on-accent hover:bg-accent-hover focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring-focus focus-visible:ring-offset-2 focus-visible:ring-offset-canvas',
        unavailable: 'cursor-not-allowed bg-muted text-fg-subtle opacity-70',
      },
    },
    defaultVariants: { variant: 'primary' },
  }
)

/**
 * A card's link (#9199): a quiet outline button whose hit area stretches over
 * the whole card, so the card opens anywhere. The card must be `relative`.
 */
export const cardLinkClass =
  'mt-auto after:absolute after:inset-0 after:rounded-xl'

/** The Competitions and Shop card grid (#9199): one a row on a phone, four on a laptop and wider. */
export const cardGridClass =
  'grid gap-5 sm:grid-cols-2 md:grid-cols-3 lg:grid-cols-4'
