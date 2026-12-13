import { renderHook, act } from '@testing-library/react'
import { describe, it, expect, vi, beforeEach } from 'vitest'
import { useTheme } from '../useTheme'

const STORAGE_KEY = 'bjjeire-theme'

const localStorageMock = {
  getItem: vi.fn(),
  setItem: vi.fn(),
  removeItem: vi.fn(),
}

vi.stubGlobal('localStorage', localStorageMock)

function stubStorage(storedValue: string | null): void {
  localStorageMock.getItem.mockReturnValue(storedValue)
}

function setMatchMedia(prefersDark: boolean): void {
  vi.mocked(globalThis.matchMedia).mockImplementation(
    (query: string) =>
      ({
        matches: query === '(prefers-color-scheme: dark)' ? prefersDark : false,
        media: query,
        onchange: null,
        addEventListener: vi.fn(),
        removeEventListener: vi.fn(),
        dispatchEvent: vi.fn(),
      }) as unknown as MediaQueryList
  )
}

function htmlClasses(): DOMTokenList {
  return document.documentElement.classList
}

beforeEach(() => {
  vi.clearAllMocks()
  localStorageMock.getItem.mockReset()
  localStorageMock.setItem.mockReset()
  localStorageMock.getItem.mockReturnValue(null)
  document.documentElement.classList.remove('dark', 'competition')
  document.documentElement.style.colorScheme = ''
  setMatchMedia(false)
})

// #9191
describe('useTheme: the theme it opens with', () => {
  it.each([
    {
      given: 'no saved choice and a light device',
      stored: null,
      prefersDark: false,
      expected: 'light',
    },
    {
      given: 'no saved choice and a dark device',
      stored: null,
      prefersDark: true,
      expected: 'dark',
    },
    {
      given: 'a saved light choice on a dark device',
      stored: 'light',
      prefersDark: true,
      expected: 'light',
    },
    {
      given: 'a saved dark choice on a light device',
      stored: 'dark',
      prefersDark: false,
      expected: 'dark',
    },
    {
      given: 'a saved competition choice',
      stored: 'competition',
      prefersDark: false,
      expected: 'dark',
    },
    {
      given: 'an unknown saved value on a dark device',
      stored: 'blue',
      prefersDark: true,
      expected: 'dark',
    },
    {
      given: 'an unknown saved value on a light device',
      stored: 'blue',
      prefersDark: false,
      expected: 'light',
    },
  ])(
    'given $given, when the hook mounts, then the theme is $expected',
    ({ stored, prefersDark, expected }) => {
      stubStorage(stored)
      setMatchMedia(prefersDark)

      const { result } = renderHook(() => useTheme())

      expect(result.current.theme).toBe(expected)
    }
  )

  it.each([
    { given: 'no saved choice', stored: null },
    { given: 'a saved light choice', stored: 'light' },
    { given: 'an unknown saved value', stored: 'blue' },
  ])(
    'given $given, when the hook mounts, then nothing is saved, so the device setting still rules on the next visit',
    ({ stored }) => {
      stubStorage(stored)
      setMatchMedia(true)

      renderHook(() => useTheme())

      expect(localStorageMock.setItem).not.toHaveBeenCalled()
    }
  )

  it('given a saved competition choice, when the hook mounts, then dark is saved in its place and no competition class is set', () => {
    stubStorage('competition')

    renderHook(() => useTheme())

    expect(localStorageMock.setItem).toHaveBeenCalledWith(STORAGE_KEY, 'dark')
    expect(htmlClasses().contains('dark')).toBe(true)
    expect(htmlClasses().contains('competition')).toBe(false)
    expect(document.documentElement.style.colorScheme).toBe('dark')
  })
})

// #9191, edge case: a browser that blocks site storage
describe('useTheme: storage blocked', () => {
  function blockStorage(): void {
    const blocked = (): never => {
      throw new DOMException('Access denied', 'SecurityError')
    }
    localStorageMock.getItem.mockImplementation(blocked)
    localStorageMock.setItem.mockImplementation(blocked)
  }

  it('given storage that throws on a dark device, when the hook mounts, then it follows the device and does not crash', () => {
    blockStorage()
    setMatchMedia(true)

    const { result } = renderHook(() => useTheme())

    expect(result.current.theme).toBe('dark')
    expect(htmlClasses().contains('dark')).toBe(true)
  })

  it('given storage that throws, when the visitor switches, then the theme still switches for the visit', () => {
    blockStorage()
    setMatchMedia(false)
    const { result } = renderHook(() => useTheme())

    act(() => {
      result.current.toggleTheme()
    })

    expect(result.current.theme).toBe('dark')
    expect(htmlClasses().contains('dark')).toBe(true)
  })
})

// #9190
describe('useTheme: the light and dark switch', () => {
  it('given light, when the visitor switches, then the page is dark, the dark class and colour scheme are set, and dark is saved', () => {
    stubStorage('light')
    const { result } = renderHook(() => useTheme())

    act(() => {
      result.current.toggleTheme()
    })

    expect(result.current.theme).toBe('dark')
    expect(htmlClasses().contains('dark')).toBe(true)
    expect(document.documentElement.style.colorScheme).toBe('dark')
    expect(localStorageMock.setItem).toHaveBeenLastCalledWith(
      STORAGE_KEY,
      'dark'
    )
  })

  it('given dark, when the visitor switches, then the page is light, the dark class is gone, and light is saved', () => {
    stubStorage('dark')
    const { result } = renderHook(() => useTheme())

    act(() => {
      result.current.toggleTheme()
    })

    expect(result.current.theme).toBe('light')
    expect(htmlClasses().contains('dark')).toBe(false)
    expect(document.documentElement.style.colorScheme).toBe('light')
    expect(localStorageMock.setItem).toHaveBeenLastCalledWith(
      STORAGE_KEY,
      'light'
    )
  })

  it('given a page left with the old competition class, when the visitor switches back and forth, then the competition class is never set', () => {
    htmlClasses().add('competition')
    stubStorage('light')
    const { result } = renderHook(() => useTheme())

    for (let i = 0; i < 3; i += 1) {
      act(() => {
        result.current.toggleTheme()
      })
      expect(htmlClasses().contains('competition')).toBe(false)
    }
    expect(result.current.theme).toBe('dark')
  })
})
