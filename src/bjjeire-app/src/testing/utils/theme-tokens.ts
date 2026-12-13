import { readFileSync } from 'node:fs'
import { join } from 'node:path'
import type { TokenFiles } from '@/lib/theme-tokens'

/**
 * The stylesheet as written. Read from disk: Vitest serves every CSS import,
 * `?raw` included, as an empty string.
 */
export const indexCss = readFileSync(
  join(import.meta.dirname, '..', '..', 'index.css'),
  'utf8'
)

/** Every DTCG file under `tokens/`, keyed by its path from the app root. */
export const tokenFiles: TokenFiles = import.meta.glob('/tokens/*.json', {
  eager: true,
  import: 'default',
})

function channels(hex: string): number[] {
  const digits = hex.replace('#', '')
  return [0, 2, 4, 6]
    .map(at => digits.slice(at, at + 2))
    .filter(pair => pair.length === 2)
    .map(pair => Number.parseInt(pair, 16))
}

/** A colour with alpha, laid over an opaque background, as the browser paints it. */
export function composite(hex: string, background: string): string {
  const [r, g, b, a = 255] = channels(hex)
  const [br, bg, bb] = channels(background)
  const alpha = a / 255
  const mix = (top: number, bottom: number): string =>
    Math.round(top * alpha + bottom * (1 - alpha))
      .toString(16)
      .padStart(2, '0')
  return `#${mix(r, br)}${mix(g, bg)}${mix(b, bb)}`
}

function luminance(hex: string): number {
  const [r, g, b] = channels(hex).map(channel => {
    const c = channel / 255
    return c <= 0.03928 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4
  })
  return 0.2126 * r + 0.7152 * g + 0.0722 * b
}

/** WCAG 2.x contrast ratio; a translucent foreground is composited first. */
export function contrast(foreground: string, background: string): number {
  const fg = composite(foreground, background)
  const [hi, lo] = [luminance(fg), luminance(background)].sort((x, y) => y - x)
  return (hi + 0.05) / (lo + 0.05)
}
