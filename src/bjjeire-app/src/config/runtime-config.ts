import * as z from 'zod/mini'
import { applyBranding, type Branding } from '@/config/branding'
import { env } from '@/config/env'

const optionalUrl = z._default(z.union([z.url(), z.literal('')]), '')

const ConfigSchema = z.object({
  apiUrl: z._default(z.string(), ''),
  appUrl: z.url(),
  organisationName: z.string().check(z.trim(), z.minLength(1), z.maxLength(80)),
  logoUrl: optionalUrl,
  faviconUrl: optionalUrl,
  contactEmail: z.email(),
  athleteClientId: z._default(z.string(), ''),
  athleteAuthority: optionalUrl,
  athleteScope: z._default(z.string(), ''),
  staffIssuer: optionalUrl,
  msalClientId: z._default(z.string(), ''),
  msalAuthority: optionalUrl,
  msalApiScope: z._default(z.string(), ''),
  socialInstagramUrl: optionalUrl,
  socialFacebookUrl: optionalUrl,
  githubUrl: optionalUrl,
  cfBeaconToken: z._default(z.string(), ''),
  localSignIn: z._default(
    z.pipe(
      z.enum(['true', 'false']),
      z.transform(value => value === 'true')
    ),
    false
  ),
})

export type RuntimeConfig = z.infer<typeof ConfigSchema>

export type LoadResult =
  | { status: 'absent' }
  | { status: 'ok'; config: RuntimeConfig }
  | { status: 'invalid' }

export async function loadRuntimeConfig(
  fetchImpl: typeof fetch = fetch
): Promise<LoadResult> {
  let response: Response
  try {
    response = await fetchImpl('/config.json', { cache: 'no-store' })
  } catch {
    return { status: 'invalid' }
  }
  if (response.status === 404) {
    return { status: 'absent' }
  }
  if (!response.ok) {
    return { status: 'invalid' }
  }
  const type = response.headers.get('content-type') ?? ''
  if (type.includes('text/html')) {
    return { status: 'absent' }
  }
  let body: unknown
  try {
    body = await response.json()
  } catch {
    return { status: 'absent' }
  }
  const parsed = ConfigSchema.safeParse(body)
  if (!parsed.success) {
    return { status: 'invalid' }
  }
  return { status: 'ok', config: parsed.data }
}

/** Branding for a load. Absent uses the Vite variables. Invalid is null: the site must not render. */
export function brandingFrom(loaded: LoadResult): Branding | null {
  if (loaded.status === 'invalid') {
    return null
  }
  if (loaded.status === 'absent') {
    if (!env.ORGANISATION_NAME || !env.CONTACT_EMAIL) {
      return null
    }
    return {
      organisationName: env.ORGANISATION_NAME,
      logoUrl: env.LOGO_URL,
      faviconUrl: env.FAVICON_URL,
      contactEmail: env.CONTACT_EMAIL,
    }
  }
  return {
    organisationName: loaded.config.organisationName,
    logoUrl: loaded.config.logoUrl,
    faviconUrl: loaded.config.faviconUrl,
    contactEmail: loaded.config.contactEmail,
  }
}

export function applyRuntimeConfig(config: RuntimeConfig): void {
  env.API_URL = config.apiUrl
  env.APP_URL = config.appUrl
  env.ORGANISATION_NAME = config.organisationName
  env.LOGO_URL = config.logoUrl
  env.FAVICON_URL = config.faviconUrl
  env.CONTACT_EMAIL = config.contactEmail
  env.ACCOUNT_CLIENT_ID = config.athleteClientId
  env.ACCOUNT_AUTHORITY = config.athleteAuthority
  env.ACCOUNT_SCOPE = config.athleteScope
  env.MSAL_CLIENT_ID = config.msalClientId
  env.MSAL_AUTHORITY = config.msalAuthority
  env.MSAL_API_SCOPE = config.msalApiScope
  env.SOCIAL_INSTAGRAM_URL = config.socialInstagramUrl
  env.SOCIAL_FACEBOOK_URL = config.socialFacebookUrl
  env.GITHUB_URL = config.githubUrl
  env.CF_BEACON_TOKEN = config.cfBeaconToken
  env.LOCAL_SIGN_IN = config.localSignIn
  applyBranding({
    organisationName: config.organisationName,
    logoUrl: config.logoUrl,
    faviconUrl: config.faviconUrl,
    contactEmail: config.contactEmail,
  })
}
