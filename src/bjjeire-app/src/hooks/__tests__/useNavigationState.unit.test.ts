import { renderHook, act } from '@testing-library/react'
import { describe, it, expect } from 'vitest'
import { useNavigationState } from '@/hooks/useNavigationState'

describe('useNavigationState', () => {
  it('given a fresh hook, when it first renders, then the mobile menu is closed', () => {
    const { result } = renderHook(() => useNavigationState())

    expect(result.current.isMobileMenuOpen).toBe(false)
  })

  it('given a closed mobile menu, when it is toggled twice, then it opens and closes again', () => {
    const { result } = renderHook(() => useNavigationState())

    act(() => result.current.toggleMobileMenu())
    expect(result.current.isMobileMenuOpen).toBe(true)

    act(() => result.current.toggleMobileMenu())
    expect(result.current.isMobileMenuOpen).toBe(false)
  })

  it('given any mobile menu state, when close is called, then the menu is closed', () => {
    const { result } = renderHook(() => useNavigationState())

    act(() => result.current.closeMobileMenu())
    expect(result.current.isMobileMenuOpen).toBe(false)

    act(() => result.current.toggleMobileMenu())
    act(() => result.current.closeMobileMenu())
    expect(result.current.isMobileMenuOpen).toBe(false)
  })
})
