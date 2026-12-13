import type { JSX } from 'react'

export interface ListPageHeaderTestIds {
  root: string
  title: string
  total: string
}

interface ListPageHeaderProps {
  title: string
  totalLabel?: string
  showTotal?: boolean
  titleAs?: 'h1' | 'h2'
  testIds: ListPageHeaderTestIds
}

export const ListPageHeader = function ListPageHeader({
  title,
  totalLabel,
  showTotal = false,
  titleAs: Title = 'h2',
  testIds,
}: ListPageHeaderProps): JSX.Element {
  // #9199: the title alone, on the page, with no box or empty line under it.
  return (
    <header className="mb-6 space-y-3" data-testid={testIds.root}>
      <Title
        className="display-expanded text-3xl font-bold tracking-tight text-fg sm:text-4xl"
        data-testid={testIds.title}
      >
        {title}
      </Title>
      {showTotal && totalLabel && (
        <p
          className="inline-flex items-center rounded-full bg-muted px-3 py-1 text-xs font-semibold text-fg-muted ring-1 ring-hairline"
          data-testid={testIds.total}
          aria-live="polite"
        >
          {totalLabel}
        </p>
      )}
    </header>
  )
}
