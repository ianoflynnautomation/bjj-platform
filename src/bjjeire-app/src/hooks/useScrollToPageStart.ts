import { useLayoutEffect, useRef } from 'react'
import { NavigationType, useLocation, useNavigationType } from 'react-router'

/**
 * Opens a page at its start when a link or redirect changes the path. Back and
 * Forward keep the browser's own position, and a link with a hash is left alone.
 */
export function useScrollToPageStart(): void {
  const { pathname, hash } = useLocation()
  const navigationType = useNavigationType()
  const shownPathname = useRef(pathname)

  useLayoutEffect(() => {
    if (shownPathname.current === pathname) {
      return
    }
    shownPathname.current = pathname
    if (navigationType === NavigationType.Pop || hash) {
      return
    }
    // Instant, or the document's smooth scrolling animates up the new page.
    window.scrollTo({ top: 0, left: 0, behavior: 'instant' })
  }, [pathname, hash, navigationType])
}
