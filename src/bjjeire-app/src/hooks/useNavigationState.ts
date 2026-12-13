import { useState, useCallback } from 'react'

interface NavigationState {
  isMobileMenuOpen: boolean
  toggleMobileMenu: () => void
  closeMobileMenu: () => void
}

export function useNavigationState(): NavigationState {
  const [isMobileMenuOpen, setIsMobileMenuOpen] = useState(false)

  const toggleMobileMenu = useCallback(
    () => setIsMobileMenuOpen(prev => !prev),
    []
  )
  const closeMobileMenu = useCallback(() => setIsMobileMenuOpen(false), [])

  return { isMobileMenuOpen, toggleMobileMenu, closeMobileMenu }
}
