import { readdirSync, readFileSync, statSync } from 'node:fs'
import { join } from 'node:path'
import { describe, expect, it } from 'vitest'

const appRoot = join(import.meta.dirname, '../../..')
const srcRoot = join(appRoot, 'src')
const BRAND = /BJJ Éire|BJJ Eire|bjjeire\.com/

function filesUnder(dir: string): string[] {
  const found: string[] = []
  for (const name of readdirSync(dir)) {
    const path = join(dir, name)
    if (statSync(path).isDirectory()) {
      if (
        name === '__tests__' ||
        name === 'testing' ||
        name === 'node_modules'
      ) {
        continue
      }
      found.push(...filesUnder(path))
      continue
    }
    found.push(path)
  }
  return found
}

function isScanned(path: string): boolean {
  if (path.includes('.test.') || path.includes('.spec.')) {
    return false
  }
  if (path.endsWith('.tsx')) {
    return true
  }
  return path.endsWith('.ts') && path.includes(join('config', 'content'))
}

describe('brand literals', () => {
  // T025, #9141: the shipped copy names the organisation from config, not a fixed brand.
  it('given the site source, when it is scanned, then no component or content file names BJJ Éire or bjjeire.com', () => {
    const hits: string[] = []
    for (const path of filesUnder(srcRoot)) {
      if (!isScanned(path)) {
        continue
      }
      const lines = readFileSync(path, 'utf8').split('\n')
      lines.forEach((line, index) => {
        if (BRAND.test(line)) {
          hits.push(`${path}:${index + 1}: ${line.trim()}`)
        }
      })
    }

    expect(hits).toEqual([])
  })
})
