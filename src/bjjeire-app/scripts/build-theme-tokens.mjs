/**
 * Regenerates the theme block of src/index.css from tokens/*.json (ADR-0031).
 *
 *   npm run tokens:build   rewrite the block
 *   npm run tokens:check   exit 1 when the block is out of date
 *
 * Imports the generator's TypeScript directly (Node's built-in type stripping).
 */
import { readFileSync, readdirSync, writeFileSync } from 'node:fs'
import { join } from 'node:path'
import { fileURLToPath } from 'node:url'
import { replaceGeneratedBlock } from '../src/lib/theme-tokens.ts'

const appRoot = fileURLToPath(new URL('..', import.meta.url))
const tokensDir = join(appRoot, 'tokens')
const cssPath = join(appRoot, 'src', 'index.css')

const files = Object.fromEntries(
  readdirSync(tokensDir)
    .filter(name => name.endsWith('.json'))
    .sort()
    .map(name => [
      `/tokens/${name}`,
      JSON.parse(readFileSync(join(tokensDir, name), 'utf8')),
    ])
)

const current = readFileSync(cssPath, 'utf8')
const next = replaceGeneratedBlock(current, files)

if (process.argv.includes('--check')) {
  if (next !== current) {
    console.error(
      'src/index.css is out of date with tokens/*.json: run npm run tokens:build'
    )
    process.exit(1)
  }
  console.warn('src/index.css matches tokens/*.json')
} else {
  writeFileSync(cssPath, next)
  console.warn('src/index.css regenerated from tokens/*.json')
}
