import { afterEach, describe, expect, it } from 'vitest'
import { resetBranding } from '@/config/branding'
import { env } from '@/config/env'
import {
  applyRuntimeConfig,
  brandingFrom,
  loadRuntimeConfig,
  type LoadResult,
} from '@/config/runtime-config'

const saved = { ...env }

function response(
  body: string,
  status = 200,
  type = 'application/json'
): Response {
  return new Response(body, {
    status,
    headers: { 'content-type': type },
  })
}

const valid = {
  appUrl: 'https://northside.example',
  organisationName: 'Northside Grappling',
  contactEmail: 'hello@northside.example',
}

afterEach(() => {
  Object.assign(env, saved)
  resetBranding()
})

describe('loadRuntimeConfig', () => {
  // #9142
  it('given the network fails, when config is loaded, then it is invalid', async () => {
    const loaded = await loadRuntimeConfig(() =>
      Promise.reject(new Error('down'))
    )

    expect(loaded.status).toBe('invalid')
  })

  it('given a 404, when config is loaded, then it is absent', async () => {
    const loaded = await loadRuntimeConfig(() =>
      Promise.resolve(response('', 404))
    )

    expect(loaded.status).toBe('absent')
  })

  it('given a server error, when config is loaded, then it is invalid', async () => {
    const loaded = await loadRuntimeConfig(() =>
      Promise.resolve(response('nope', 500, 'text/plain'))
    )

    expect(loaded.status).toBe('invalid')
  })

  it('given an HTML document, when config is loaded, then it is absent', async () => {
    const loaded = await loadRuntimeConfig(() =>
      Promise.resolve(response('<html></html>', 200, 'text/html'))
    )

    expect(loaded.status).toBe('absent')
  })

  it('given a body that is not JSON, when config is loaded, then it is absent', async () => {
    const loaded = await loadRuntimeConfig(() =>
      Promise.resolve(response('not-json', 200))
    )

    expect(loaded.status).toBe('absent')
  })

  it.each([
    [{ apiUrl: '/api' }, 'name'],
    [{ ...valid, contactEmail: 'not-an-email' }, 'email'],
    [{ ...valid, organisationName: 'x'.repeat(81) }, 'long name'],
    [{ ...valid, organisationName: '   ' }, 'blank name'],
    [{ ...valid, logoUrl: 'not-a-url' }, 'logo'],
    [{ ...valid, faviconUrl: 'not-a-url' }, 'favicon'],
    [{ ...valid, appUrl: 'northside' }, 'address'],
    [{ ...valid, app: { themeColour: 'blue' } }, 'theme'],
  ])(
    'given config with an invalid %s, when it is loaded, then it is invalid',
    async (body, _label) => {
      const loaded = await loadRuntimeConfig(() =>
        Promise.resolve(response(JSON.stringify(body)))
      )

      expect(loaded.status).toBe('invalid')
    }
  )

  it('given a valid config with an empty logo and favicon, when it is loaded, then it is accepted and the name is trimmed', async () => {
    const loaded = await loadRuntimeConfig(() =>
      Promise.resolve(
        response(
          JSON.stringify({
            ...valid,
            organisationName: '  Northside Grappling  ',
            logoUrl: '',
            faviconUrl: '',
            localSignIn: 'true',
          })
        )
      )
    )

    expect(loaded.status).toBe('ok')
    if (loaded.status !== 'ok') {
      return
    }
    expect(loaded.config.organisationName).toBe('Northside Grappling')
    expect(loaded.config.logoUrl).toBe('')
    expect(loaded.config.faviconUrl).toBe('')
    expect(loaded.config.localSignIn).toBe(true)
    expect(loaded.config.app.themeColour).toBe('#141517')
    expect(loaded.config.push.vapidPublicKey).toBe('')
  })
})

describe('brandingFrom', () => {
  // #9142
  it('given an invalid load, when branding is read, then nothing is returned', () => {
    expect(brandingFrom({ status: 'invalid' })).toBeNull()
  })

  it('given an absent file, when branding is read, then the Vite values are used', () => {
    const absent: LoadResult = { status: 'absent' }

    expect(brandingFrom(absent)).toEqual({
      organisationName: 'BJJ Éire',
      logoUrl: '',
      faviconUrl: '',
      contactEmail: 'info@bjj-eire.com',
    })
  })
})

describe('applyRuntimeConfig', () => {
  // #9141
  it('given a valid config, when it is applied, then the public settings replace the Vite values', async () => {
    const loaded = await loadRuntimeConfig(() =>
      Promise.resolve(
        response(
          JSON.stringify({
            ...valid,
            apiUrl: '/api',
            athleteClientId: 'athlete-client',
            localSignIn: 'false',
          })
        )
      )
    )
    if (loaded.status !== 'ok') {
      throw new Error('expected a valid config')
    }

    applyRuntimeConfig(loaded.config)

    expect(env.API_URL).toBe('/api')
    expect(env.APP_URL).toBe('https://northside.example')
    expect(env.ORGANISATION_NAME).toBe('Northside Grappling')
    expect(env.CONTACT_EMAIL).toBe('hello@northside.example')
    expect(env.ACCOUNT_CLIENT_ID).toBe('athlete-client')
    expect(env.LOCAL_SIGN_IN).toBe(false)
  })
})
