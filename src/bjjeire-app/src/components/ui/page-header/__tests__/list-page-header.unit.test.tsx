import { render, screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { ListPageHeader } from '@/components/ui/page-header/list-page-header'

const testIds = { root: 'root', title: 'title', total: 'total' }

// #9199: a header with no count is the title alone, with no empty box or reserved line under it.
describe('ListPageHeader', () => {
  it('given no count, when it renders, then the header holds the title and nothing else', () => {
    render(<ListPageHeader title="Shop" titleAs="h1" testIds={testIds} />)

    const root = screen.getByTestId('root')
    expect(root.children).toHaveLength(1)
    expect(root.firstElementChild).toBe(
      screen.getByRole('heading', { level: 1, name: 'Shop' })
    )
    expect(root.className).not.toMatch(/\bring-1\b|\bbg-surface/)
  })

  it('given a count, when it renders, then the count follows the title and is announced politely', () => {
    render(
      <ListPageHeader
        title="Shop"
        totalLabel="3 products"
        showTotal
        testIds={testIds}
      />
    )

    expect(screen.getByTestId('total')).toHaveTextContent('3 products')
    expect(screen.getByTestId('total')).toHaveAttribute('aria-live', 'polite')
  })
})
