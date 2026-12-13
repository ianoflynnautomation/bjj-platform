import { describe, expect, it } from 'vitest'
import { features, featureSubRoutes } from '@/config/features'
import { createFeatureFlagClient } from '../client'
import {
  DEFAULT_FLAGS,
  FEATURE_FLAGS,
  FEATURE_FLAG_NAMES,
} from '../definitions'

describe('createFeatureFlagClient', () => {
  it('given a resolved snapshot, when a flag is read, then only a strict true is enabled', () => {
    const client = createFeatureFlagClient({
      ...DEFAULT_FLAGS,
      Merch: true,
    })

    expect(client.isEnabled('Merch')).toBe(true)
    expect(client.isEnabled('Competitions')).toBe(false)
  })

  it('given a snapshot missing a key at runtime, when that flag is read, then it fails closed', () => {
    const client = createFeatureFlagClient({})

    expect(client.isEnabled('Competitions')).toBe(false)
  })
})

describe('feature flag catalogue', () => {
  // #9011: Competitions follows Competitions and Shop follows Merch (spec 006).
  it('given the route table, when it is compared with the catalogue, then every flag has its landing page and its sub-pages', () => {
    expect(featureSubRoutes.map(route => route.flag)).toContain('Competitions')
    expect(featureSubRoutes.map(route => route.flag)).toContain('Merch')

    const landings = features.map(feature => feature.flag)
    expect([...new Set(landings)].sort()).toEqual(['Competitions', 'Merch'])
  })

  it('given the gym and insights flags, when the public route table is read, then they fail closed and have no landing page', () => {
    const landings = new Set<string>(features.map(feature => feature.flag))
    for (const name of FEATURE_FLAG_NAMES) {
      expect(FEATURE_FLAGS[name].defaultValue).toBe(false)
      if (name === 'Competitions' || name === 'Merch') {
        expect(landings.has(name)).toBe(true)
      } else {
        expect(landings.has(name)).toBe(false)
      }
    }
  })

  it('given the catalogue, when each flag is inspected, then it fail-closes and records its own wire name', () => {
    for (const name of FEATURE_FLAG_NAMES) {
      expect(FEATURE_FLAGS[name].key).toBe(name)
      expect(FEATURE_FLAGS[name].defaultValue).toBe(false)
      expect(FEATURE_FLAGS[name].description.length).toBeGreaterThan(0)
      expect(FEATURE_FLAGS[name].addedAt).toMatch(/^\d{4}-\d{2}-\d{2}$/)
    }
  })
})
