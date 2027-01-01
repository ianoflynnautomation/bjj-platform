// The site's own styles: smooth scrolling on the document is part of what this covers.
import '@/index.css'
import { render } from 'vitest-browser-react'
import { page } from 'vitest/browser'
import { afterEach, describe, expect, it } from 'vitest'
import { Link, MemoryRouter, useLocation, useNavigate } from 'react-router'
import type { JSX } from 'react'
import { useScrollToPageStart } from '../useScrollToPageStart'

const SCROLLED = 600

const TallSite = function TallSite(): JSX.Element {
  useScrollToPageStart()
  const { pathname, search, hash } = useLocation()
  const navigate = useNavigate()
  return (
    <div className="h-[3000px]">
      <nav className="fixed top-0">
        <Link to="/shop">Shop</Link>
        <Link to="/shop#sizes">Sizes</Link>
        <Link to="?page=2">Next results</Link>
        <button type="button" onClick={() => void navigate(-1)}>
          Back
        </button>
      </nav>
      <output className="fixed top-10">{`${pathname}${search}${hash}`}</output>
    </div>
  )
}

async function openScrolledDown(): Promise<void> {
  await render(
    <MemoryRouter initialEntries={['/competitions']}>
      <TallSite />
    </MemoryRouter>
  )
  scrollDown()
}

function scrollDown(): void {
  window.scrollTo({ top: SCROLLED, behavior: 'instant' })
  expect(window.scrollY).toBe(SCROLLED)
}

async function expectAddress(address: string): Promise<void> {
  await expect.element(page.getByRole('status')).toHaveTextContent(address)
}

describe('useScrollToPageStart', () => {
  afterEach(() => {
    window.scrollTo({ top: 0, behavior: 'instant' })
  })

  it('given a visitor far down a page, when they follow a link to another page, then it opens at its start at once', async () => {
    await openScrolledDown()

    await page.getByRole('link', { name: 'Shop' }).click()
    await expectAddress('/shop')

    expect(window.scrollY).toBe(0)
  })

  it('given a visitor far down a page, when they go Back, then the position is left to the browser', async () => {
    await openScrolledDown()
    await page.getByRole('link', { name: 'Shop' }).click()
    await expectAddress('/shop')
    scrollDown()

    await page.getByRole('button', { name: 'Back' }).click()
    await expectAddress('/competitions')

    expect(window.scrollY).toBe(SCROLLED)
  })

  it.each([
    ['only the query changes', 'Next results', '/competitions?page=2'],
    ['the link names a place in a page', 'Sizes', '/shop#sizes'],
  ])(
    'given a visitor far down a page, when %s, then they are not moved to the start',
    async (_case, link, address) => {
      await openScrolledDown()

      await page.getByRole('link', { name: link }).click()
      await expectAddress(address)

      expect(window.scrollY).toBe(SCROLLED)
    }
  )
})
