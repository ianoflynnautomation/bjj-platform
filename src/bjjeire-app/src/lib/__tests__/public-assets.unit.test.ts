import { existsSync, readdirSync, readFileSync, statSync } from 'node:fs'
import { join } from 'node:path'
import { describe, expect, it } from 'vitest'

const appRoot = join(import.meta.dirname, '..', '..', '..')
const publicDir = join(appRoot, 'public')
const indexHtml = readFileSync(join(appRoot, 'index.html'), 'utf8')
const manifest = JSON.parse(
  readFileSync(join(publicDir, 'site.webmanifest'), 'utf8')
) as { icons: { src: string }[] }

/** Root-relative files index.html points at, apart from the app's own source. */
const htmlAssets = [...indexHtml.matchAll(/(?:href|content|src)="(\/[^"]+)"/g)]
  .map(match => match[1])
  .filter(path => !path.startsWith('/src/'))

// #9198: the defaults a new organisation inherits are the site's own, neutral and small.
describe('public assets', () => {
  it('given index.html and the manifest, when their assets are listed, then every one is served from public/', () => {
    const missing = [
      ...htmlAssets,
      ...manifest.icons.map(icon => icon.src),
    ].filter(path => !existsSync(join(publicDir, path)))

    expect(missing).toEqual([])
  })

  it('given public/, when it is listed, then no organisation file is built in and every file is small', () => {
    const files = readdirSync(publicDir)

    expect(files.filter(name => /bjjeire|irish/i.test(name))).toEqual([])
    const oversized = files.filter(
      name => statSync(join(publicDir, name)).size > 100_000
    )
    expect(oversized).toEqual([])
  })
})
