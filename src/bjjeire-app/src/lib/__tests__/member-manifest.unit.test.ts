import { execFileSync } from 'node:child_process'
import { readFileSync } from 'node:fs'
import { join } from 'node:path'
import { describe, expect, it } from 'vitest'

const script = join(
  import.meta.dirname,
  '..',
  '..',
  '..',
  'docker-entrypoint.sh'
)

const base = {
  APP_ORGANISATION_NAME: 'Northside Grappling',
  APP_URL: 'https://northside.example',
  APP_CONTACT_EMAIL: 'hello@northside.example',
  APP_LOGO_URL: '',
  APP_FAVICON_URL: '',
  APP_API_URL: '',
  APP_ATHLETE_CLIENT_ID: '',
  APP_ATHLETE_AUTHORITY: '',
  APP_ATHLETE_SCOPE: '',
  APP_STAFF_ISSUER: '',
  APP_SOCIAL_INSTAGRAM_URL: '',
  APP_SOCIAL_FACEBOOK_URL: '',
  APP_GITHUB_URL: '',
  APP_CF_BEACON_TOKEN: '',
  APP_LOCAL_SIGN_IN: 'false',
  APP_SHORT_NAME: '',
  APP_THEME_COLOUR: '',
  APP_PUSH_VAPID_PUBLIC_KEY: '',
}

interface Rendered {
  config: {
    organisationName: string
    app: {
      shortName: string
      themeColour: string
      icons: { src: string; type: string; purpose: string }[]
    }
    push: { vapidPublicKey: string }
  }
  manifest: {
    name: string
    short_name: string
    start_url: string
    theme_color: string
    icons: { src: string; sizes: string; purpose: string }[]
  }
}

function render(extra: Record<string, string> = {}): Rendered {
  execFileSync('sh', [script, 'true'], {
    env: { ...process.env, ...base, ...extra },
  })
  return {
    config: JSON.parse(
      readFileSync('/tmp/runtime-config.json', 'utf8')
    ) as Rendered['config'],
    manifest: JSON.parse(
      readFileSync('/tmp/runtime-manifest.webmanifest', 'utf8')
    ) as Rendered['manifest'],
  }
}

describe('member app manifest', () => {
  it('given only the required organisation settings, when the image starts, then the manifest and config use the defaults', () => {
    const { config, manifest } = render()

    expect(config.organisationName).toBe('Northside Grappling')
    expect(config.app.shortName).toBe('Northside Gr')
    expect(config.app.themeColour).toBe('#141517')
    expect(config.push.vapidPublicKey).toBe('')
    expect(config.app.icons[0]?.src).toBe('/favicon.svg')
    expect(manifest.name).toBe('Northside Grappling')
    expect(manifest.short_name).toBe('Northside Gr')
    expect(manifest.start_url).toBe('/m')
    expect(manifest.theme_color).toBe('#141517')
    expect(manifest.icons.map(icon => icon.src)).toEqual([
      '/favicon.svg',
      '/favicon.svg',
      '/favicon.svg',
    ])
    expect(manifest.icons.map(icon => icon.purpose)).toEqual([
      'any',
      'any',
      'maskable',
    ])
  })

  it('given a logo and a public push key, when the image starts, then the icons and the key come from those settings', () => {
    const { config, manifest } = render({
      APP_LOGO_URL: 'https://cdn.example/logo.png',
      APP_PUSH_VAPID_PUBLIC_KEY: 'public-key',
      APP_THEME_COLOUR: '#203040',
      APP_SHORT_NAME: 'Northside',
    })

    expect(config.push.vapidPublicKey).toBe('public-key')
    expect(config.app.shortName).toBe('Northside')
    expect(config.app.themeColour).toBe('#203040')
    expect(manifest.theme_color).toBe('#203040')
    expect(manifest.icons[0]).toMatchObject({
      src: 'https://cdn.example/logo.png',
      sizes: '192x192',
    })
    expect(manifest.icons[2]?.purpose).toBe('maskable')
  })

  it('given a theme colour that is not a colour, when the image starts, then it refuses', () => {
    expect(() => render({ APP_THEME_COLOUR: 'blue' })).toThrow()
  })
})
