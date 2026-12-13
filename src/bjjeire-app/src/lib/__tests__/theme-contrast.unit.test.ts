import { describe, it, expect } from 'vitest'
import { resolveColour, type ThemeMode } from '@/lib/theme-tokens'
import {
  composite,
  contrast,
  indexCss,
  tokenFiles,
} from '@/testing/utils/theme-tokens'

const TEXT = 4.5
const CONTROL = 3

type Pair = [label: string, foreground: string, background: string, min: number]

const semantic = (path: string, mode: ThemeMode): string =>
  resolveColour(tokenFiles, `semantic.${path}`, mode)

/** A status scale step from the generated stylesheet, where the status utilities come from. */
function scale(name: string): string {
  const match = new RegExp(`--color-${name}:\\s*(#[0-9a-f]+);`).exec(indexCss)
  if (!match) {
    throw new Error(`index.css does not define --color-${name}`)
  }
  return match[1]
}

/** The status text steps each theme uses for error, warning, success and info copy. */
const STATUS_TEXT: Record<ThemeMode, string[]> = {
  light: ['danger-600', 'warning-700', 'success-700', 'info-700'],
  dark: ['danger-400', 'warning-400', 'success-400', 'info-300'],
}

function pairs(mode: ThemeMode): Pair[] {
  const s = (path: string): string => semantic(path, mode)
  const surfaces = {
    page: s('surface.page'),
    card: s('surface.card'),
    raised: s('surface.raised'),
    sunken: s('surface.sunken'),
  }
  const list: Pair[] = []
  for (const [surface, bg] of Object.entries(surfaces)) {
    list.push(
      [`body text on ${surface}`, s('text.primary'), bg, TEXT],
      [`secondary text on ${surface}`, s('text.secondary'), bg, TEXT],
      [`subtle text on ${surface}`, s('text.tertiary'), bg, TEXT],
      [`accent text on ${surface}`, s('text.link'), bg, TEXT],
      [`control border on ${surface}`, s('border.strong'), bg, CONTROL],
      [`focus ring on ${surface}`, s('focus.ring'), bg, CONTROL]
    )
    for (const step of STATUS_TEXT[mode]) {
      list.push([`${step} text on ${surface}`, scale(step), bg, TEXT])
    }
  }
  list.push(
    ['text on the accent', s('text.on-action'), s('action.primary'), TEXT],
    [
      'text on the hovered accent',
      s('text.on-action'),
      s('action.primary-hover'),
      TEXT,
    ],
    [
      'accent text on a selected item',
      s('text.link'),
      s('action.primary-subtle'),
      TEXT,
    ],
    [
      'the accent as a control on the page',
      s('action.primary'),
      surfaces.page,
      CONTROL,
    ]
  )
  return list
}

// #9194
describe.each(['light', 'dark'] as const)(
  'theme contrast: the %s theme',
  mode => {
    it.each(pairs(mode))(
      'given %s, when it is measured, then it meets WCAG 2.1 AA',
      (_label, foreground, background, min) => {
        expect(contrast(foreground, background)).toBeGreaterThanOrEqual(min)
      }
    )

    it('given the decorative hairline, when it is laid on the page, then it stays visibly quieter than a control border', () => {
      const page = semantic('surface.page', mode)
      const hairline = composite(semantic('border.default', mode), page)

      expect(contrast(hairline, page)).toBeLessThan(
        contrast(semantic('border.strong', mode), page)
      )
    })
  }
)
