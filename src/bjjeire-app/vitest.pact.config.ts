/// <reference types="vitest" />

import { defineConfig, mergeConfig } from 'vitest/config'
import { baseTestConfig, sharedExclude } from './vitest.base'

export default mergeConfig(
  baseTestConfig(),
  defineConfig({
    test: {
      name: 'pact',
      environment: 'node',
      include: ['src/**/*.pact.test.ts'],
      exclude: sharedExclude,
      setupFiles: ['./src/contracts/pact/pact-test-setup.ts'],
      sequence: { groupOrder: 4 },
      fileParallelism: false,
      maxWorkers: 1,
      maxConcurrency: 1,
      slowTestThreshold: 2000,
    },
  })
)
