import { env } from '@/config/env'

export interface Branding {
  organisationName: string
  logoUrl: string
  faviconUrl: string
  contactEmail: string
}

let applied: Branding | null = null

export function branding(): Branding {
  if (applied) {
    return applied
  }
  return {
    organisationName: env.ORGANISATION_NAME,
    logoUrl: env.LOGO_URL,
    faviconUrl: env.FAVICON_URL,
    contactEmail: env.CONTACT_EMAIL,
  }
}

export function applyBranding(next: Branding): void {
  applied = next
  if (typeof document === 'undefined' || !next.faviconUrl) {
    return
  }
  const icon = document.querySelector<HTMLLinkElement>('link[rel="icon"]')
  if (icon) {
    icon.href = next.faviconUrl
  }
}

export function resetBranding(): void {
  applied = null
}
