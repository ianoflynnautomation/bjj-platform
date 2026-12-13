import { cva } from 'class-variance-authority'

export const badgeVariants = cva(
  'inline-flex items-center rounded-full font-semibold uppercase tracking-wider ring-1',
  {
    variants: {
      colorScheme: {
        success:
          'bg-success-50 text-success-800 ring-success-700/20 dark:bg-success-950/50 dark:text-success-300 dark:ring-success-400/20',
        slate:
          'bg-ink-100 text-ink-700 ring-ink-400/30 dark:bg-ink-800 dark:text-ink-200 dark:ring-ink-500/30',
        amber:
          'bg-warning-50 text-warning-800 ring-warning-700/20 dark:bg-warning-950/50 dark:text-warning-400 dark:ring-warning-500/25',
        red: 'bg-danger-50 text-danger-700 ring-danger-600/20 dark:bg-danger-950/50 dark:text-danger-400 dark:ring-danger-500/25',
        blue: 'bg-info-500/10 text-info-700 ring-info-500/25 dark:bg-info-600/20 dark:text-info-300',
        neutral:
          'bg-ink-100 text-ink-700 ring-ink-400/30 dark:bg-ink-800 dark:text-ink-200 dark:ring-ink-500/30',
        beltWhite:
          'bg-ink-50 text-ink-700 ring-ink-400/40 dark:bg-white/10 dark:text-ink-50 dark:ring-white/20',
        beltBlue:
          'bg-belt-blue-100 text-belt-blue-800 ring-belt-blue-700/20 dark:bg-belt-blue-950/50 dark:text-belt-blue-200 dark:ring-belt-blue-400/25',
        beltPurple:
          'bg-belt-purple-100 text-belt-purple-800 ring-belt-purple-700/20 dark:bg-belt-purple-950/50 dark:text-belt-purple-300 dark:ring-belt-purple-500/25',
        beltBrown:
          'bg-belt-brown-100 text-belt-brown-800 ring-belt-brown-600/25 dark:bg-belt-brown-950/60 dark:text-belt-brown-200 dark:ring-belt-brown-500/30',
        beltBlack:
          'bg-ink-800 text-ink-50 ring-ink-600/40 dark:bg-ink-950 dark:text-ink-50 dark:ring-white/15',
      },
      size: {
        xs: 'px-2.5 py-0.5 text-xs',
        sm: 'px-3 py-1 text-sm',
      },
    },
    defaultVariants: { colorScheme: 'neutral', size: 'xs' },
  }
)
