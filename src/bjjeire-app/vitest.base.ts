import type { UserConfig } from 'vitest/config'
import { sharedPlugins } from './vite.base.config'

export function baseTestConfig(): UserConfig {
  return {
    plugins: sharedPlugins(),
    resolve: {
      tsconfigPaths: true,
    },
    test: {
      globals: true,
      restoreMocks: true,
      env: {
        VITE_APP_ORGANISATION_NAME: 'BJJ Éire',
        VITE_APP_CONTACT_EMAIL: 'info@bjj-eire.com',
      },
    },
  }
}

export const sharedExclude = ['**/node_modules/**', '**/dist/**', '**/e2e/**']
