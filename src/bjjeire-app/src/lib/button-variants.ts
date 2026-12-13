import { cva } from 'class-variance-authority'

export const buttonVariants = cva(
  'inline-flex items-center justify-center rounded-lg font-medium transition-colors focus:outline-none focus-visible:ring-2 focus-visible:ring-ring-focus focus-visible:ring-offset-2 focus-visible:ring-offset-canvas disabled:pointer-events-none disabled:cursor-not-allowed disabled:opacity-50',
  {
    variants: {
      variant: {
        gradient:
          'border border-accent bg-accent text-on-accent hover:border-accent-hover hover:bg-accent-hover',
        solid:
          'border border-accent bg-accent text-on-accent hover:border-accent-hover hover:bg-accent-hover',
        outline:
          'border border-border-strong bg-transparent text-fg hover:bg-muted',
        ghost:
          'border border-transparent bg-transparent text-accent hover:bg-muted hover:text-accent-hover',
      },
      size: {
        sm: 'px-3 py-1.5 text-sm',
        md: 'px-4 py-2 text-sm',
        lg: 'px-5 py-3 text-base',
      },
    },
    defaultVariants: { variant: 'gradient', size: 'md' },
  }
)
