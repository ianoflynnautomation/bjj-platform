import { describe, it, expect } from 'vitest'
import {
  buildThemeCss,
  generatedBlockOf,
  resolveColour,
  semanticTokens,
} from '@/lib/theme-tokens'
import { indexCss, tokenFiles } from '@/testing/utils/theme-tokens'

const sources: Record<string, string> = import.meta.glob(
  [
    '/src/**/*.{ts,tsx,css}',
    '!/src/**/__tests__/**',
    '!/src/types/generated/**',
  ],
  { eager: true, query: '?raw', import: 'default' }
)

/** Values of the retired academy palette: pine, oatmeal, brass, copper, Bitcoin orange. */
// ds-allow-hardcode:start: the retired values this test proves are gone.
const OLD_PALETTE = [
  '#3f6f56',
  '#274838',
  '#325a46',
  '#82ab90',
  '#efede4',
  '#f7f5ee',
  '#f4f2ea',
  '#c5a56a',
  '#b08a4a',
  '#d4b483',
  '#f7931a',
  '#e07d0f',
]
// ds-allow-hardcode:end

/** Tailwind utilities from the retired palette, the Bitcoin button and competition mode. */
const RETIRED_UTILITY =
  /\b(?:primary|accent)-(?:50|[1-9]00|950)\b|\b(?:bg|text|border|ring)-bitcoin\b|\bcompetition:(?=[a-z[!])/

function cssValueOf(block: string, selector: string, name: string): string {
  const start = block.indexOf(`${selector} {`)
  const body = block.slice(start, block.indexOf('}', start))
  const match = new RegExp(`--${name}:\\s*([^;]+);`).exec(body)
  if (!match) {
    throw new Error(`${selector} does not define --${name}`)
  }
  return match[1].trim()
}

describe('theme tokens: the generated stylesheet', () => {
  // #9197 keeps the site and the gates on the same values (ADR-0031).
  it('given the DTCG tokens, when the theme block is generated, then index.css holds exactly that block', () => {
    expect(generatedBlockOf(indexCss)).toBe(buildThemeCss(tokenFiles))
  })
})

// #9192
describe('theme tokens: neutral palette with one indigo accent', () => {
  it('given index.css, when it is read, then no old-palette colour, weave background, Bitcoin colour or competition theme remains', () => {
    const css = indexCss.toLowerCase()

    for (const hex of OLD_PALETTE) {
      expect(css).not.toContain(hex)
    }
    expect(css).not.toMatch(/weave|body::before|bitcoin|competition/)
  })

  it('given the SPA source, when it is scanned, then no component uses a retired palette utility, the Bitcoin button colour or a competition variant', () => {
    const offenders = Object.entries(sources)
      .filter(([, text]) => RETIRED_UTILITY.test(text))
      .map(([path]) => path)

    expect(offenders).toEqual([])
  })

  it.each(['light', 'dark'] as const)(
    'given the %s theme, when the accent is resolved, then it is the indigo the ADR names',
    mode => {
      const expected = mode === 'light' ? '#4F46E5' : '#818CF8' // ds-allow-hardcode: the ADR's accent values under test

      expect(resolveColour(tokenFiles, 'semantic.text.link', mode)).toBe(
        expected
      )
      expect(resolveColour(tokenFiles, 'semantic.action.primary', mode)).toBe(
        expected
      )
    }
  )

  it.each(['light', 'dark'] as const)(
    'given the %s theme, when the stylesheet is read, then the accent and every semantic colour are defined',
    mode => {
      const selector = mode === 'light' ? ':root' : 'html.dark'
      const block = generatedBlockOf(indexCss)

      for (const token of semanticTokens(tokenFiles, mode)) {
        expect(cssValueOf(block, selector, `ui-${token.cssName}`)).not.toBe('')
      }
      expect(cssValueOf(block, selector, 'ui-accent')).toBe(
        resolveColour(tokenFiles, 'semantic.text.link', mode).toLowerCase()
      )
    }
  )

  it('given the status colours, when they are compared with the accent, then error, warning and success are each distinct from it and from each other', () => {
    const block = generatedBlockOf(indexCss)
    const status = ['danger', 'warning', 'success'].map(family =>
      cssValueOf(block, '@theme', `color-${family}-600`)
    )
    const accents = [
      resolveColour(tokenFiles, 'semantic.text.link', 'light'),
      resolveColour(tokenFiles, 'semantic.text.link', 'dark'),
    ].map(hex => hex.toLowerCase())

    expect(new Set(status).size).toBe(3)
    for (const colour of status) {
      expect(accents).not.toContain(colour)
    }
  })
})

// #9193
describe('theme tokens: typefaces', () => {
  it('given the font tokens, when the stylesheet is read, then headings and body name Inter first and code keeps the monospace face', () => {
    const block = generatedBlockOf(indexCss)

    expect(cssValueOf(block, '@theme', 'font-sans')).toMatch(
      /^'Inter Variable',/
    )
    expect(cssValueOf(block, '@theme', 'font-display')).toMatch(
      /^'Inter Variable',/
    )
    expect(cssValueOf(block, '@theme', 'font-mono')).toMatch(
      /^'JetBrains Mono Variable',.*monospace$/
    )
  })

  it('given the entry point, when its imports are read, then every font is a self-hosted package and the retired faces are gone', () => {
    const main = sources['/src/main.tsx']
    const css = Object.values(sources).join('\n')

    expect(main).toContain("import '@fontsource-variable/inter'")
    expect(main).toContain("import '@fontsource-variable/jetbrains-mono'")
    expect(main).not.toMatch(/archivo|hanken-grotesk/)
    expect(css).not.toMatch(/fonts\.googleapis|fonts\.gstatic|use\.typekit/)
  })
})
