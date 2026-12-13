import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import ConfigurationErrorPage from '@/pages/ConfigurationErrorPage'
import { preloadRoute } from '@/config/route-preload'
import { applyBranding } from '@/config/branding'
import { env } from '@/config/env'
import {
  applyRuntimeConfig,
  brandingFrom,
  loadRuntimeConfig,
} from '@/config/runtime-config'
import { queryConfig } from '@/lib/react-query'
import {
  DEFAULT_FLAGS,
  FeatureFlagProvider,
  loadFeatureFlags,
  type FeatureFlagsMap,
} from '@/features/feature-flags'
import { logger } from '@/lib/logger'
import { initCloudflareAnalytics } from '@/services/cloudflare-analytics'
import App from './App'

const queryClient = new QueryClient({
  defaultOptions: queryConfig,
})

function setMeta(selector: string, value: string): void {
  const node = document.querySelector(selector)
  if (!node) {
    return
  }
  node.setAttribute(node.tagName === 'LINK' ? 'href' : 'content', value)
}

/** Public meta the HTML ships blank, filled from the organisation once config is known (#9141). */
function applyDocumentMeta(name: string, appUrl: string): void {
  setMeta('meta[property="og:site_name"]', name)
  if (!appUrl) {
    return
  }
  setMeta('meta[property="og:url"]', appUrl)
  setMeta('link[rel="canonical"]', appUrl)
  setMeta('meta[property="og:image"]', `${appUrl}/og-image.png`)
  setMeta('meta[name="twitter:image"]', `${appUrl}/og-image.png`)
}

function renderFlags(container: HTMLElement, flags: FeatureFlagsMap): void {
  createRoot(container).render(
    <StrictMode>
      <QueryClientProvider client={queryClient}>
        <FeatureFlagProvider flags={flags} live>
          <App />
        </FeatureFlagProvider>
      </QueryClientProvider>
    </StrictMode>
  )
}

/** Loads `/config.json` before anything else. An invalid file renders only the error page (#9142). */
export async function bootstrap(container: HTMLElement): Promise<void> {
  const loaded = await loadRuntimeConfig()
  const next = brandingFrom(loaded)
  if (!next) {
    createRoot(container).render(
      <StrictMode>
        <ConfigurationErrorPage />
      </StrictMode>
    )
    return
  }
  if (loaded.status === 'ok') {
    applyRuntimeConfig(loaded.config)
    applyDocumentMeta(loaded.config.organisationName, loaded.config.appUrl)
  } else {
    applyBranding(next)
    applyDocumentMeta(next.organisationName, env.APP_URL)
  }

  const routeReady = preloadRoute(globalThis.location.pathname)
  let flags: FeatureFlagsMap = DEFAULT_FLAGS
  try {
    flags = await loadFeatureFlags()
  } catch (error) {
    logger.error('Unexpected error resolving feature flags', error)
  }
  await routeReady
  renderFlags(container, flags)
  initCloudflareAnalytics()
}
