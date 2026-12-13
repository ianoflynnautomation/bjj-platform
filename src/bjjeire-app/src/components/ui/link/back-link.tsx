import type { JSX } from 'react'
import { Link } from 'react-router'
import { ArrowLeftIcon } from '@heroicons/react/20/solid'
import { cn } from '@/lib/cn'

interface BackLinkProps {
  to: string
  label: string
  className?: string
  dataTestId?: string
}

/** The one back link (#9199): a decorative arrow and "Back to …", above the page title. */
export const BackLink = function BackLink({
  to,
  label,
  className,
  dataTestId,
}: BackLinkProps): JSX.Element {
  return (
    <Link
      to={to}
      className={cn(
        'inline-flex min-h-11 items-center gap-1.5 rounded-sm text-sm font-semibold text-fg-muted underline-offset-2 transition-colors hover:text-fg hover:underline focus:outline-none focus-visible:ring-2 focus-visible:ring-ring-focus',
        className
      )}
      data-testid={dataTestId}
    >
      <ArrowLeftIcon className="h-4 w-4" aria-hidden="true" />
      {label}
    </Link>
  )
}
