import { useEffect, useState } from 'react'

export type Theme = 'light' | 'dark'

const STORAGE_KEY = 'bjjeire-theme'

/** A browser that blocks site storage throws here; the visit then follows the device and saves nothing. */
function readSaved(): string | null {
  try {
    return localStorage.getItem(STORAGE_KEY)
  } catch {
    return null
  }
}

function save(theme: Theme): void {
  try {
    localStorage.setItem(STORAGE_KEY, theme)
  } catch {
    // Storage blocked: the theme holds for this visit only.
  }
}

/** The saved choice, the device setting when there is none; the retired competition choice opens as dark (ADR-0031). */
function getInitialTheme(): Theme {
  const stored = readSaved()
  if (stored === 'light' || stored === 'dark') {
    return stored
  }
  if (stored === 'competition') {
    return 'dark'
  }
  return globalThis.matchMedia('(prefers-color-scheme: dark)').matches
    ? 'dark'
    : 'light'
}

export function useTheme(): { theme: Theme; toggleTheme: () => void } {
  const [theme, setTheme] = useState<Theme>(getInitialTheme)

  useEffect(() => {
    const root = document.documentElement
    root.classList.toggle('dark', theme === 'dark')
    root.classList.remove('competition')
    root.style.colorScheme = theme
  }, [theme])

  // Only a choice is saved, so a visitor who never chose keeps following the device (#9191).
  // The one exception: a saved competition choice is rewritten as dark (ADR-0031).
  useEffect(() => {
    if (readSaved() === 'competition') {
      save('dark')
    }
  }, [])

  const toggleTheme = (): void => {
    const next: Theme = theme === 'light' ? 'dark' : 'light'
    setTheme(next)
    save(next)
  }

  return { theme, toggleTheme }
}
