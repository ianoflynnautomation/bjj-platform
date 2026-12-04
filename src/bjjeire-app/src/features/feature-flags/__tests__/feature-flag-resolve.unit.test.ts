import { afterEach, describe, expect, it } from 'vitest'
import { DEFAULT_FLAGS, FEATURE_FLAGS } from '../definitions'
import { readTestOverrides, resolveFlags } from '../resolve'

interface FlagTestWindow extends Window {
  __BJJEIRE_TEST_FLAG_OVERRIDES__?: unknown
}

describe('resolveFlags', () => {
  afterEach(() => {
    ;(window as FlagTestWindow).__BJJEIRE_TEST_FLAG_OVERRIDES__ = undefined
  })

  it('given no layers, when flags are resolved, then the fail-closed defaults are returned', () => {
    expect(resolveFlags([])).toEqual(DEFAULT_FLAGS)
  })

  it('given overlapping layers, when flags are resolved, then later layers win', () => {
    const result = resolveFlags([
      { Competitions: true, Merch: true },
      { Merch: false },
    ])
    expect(result.Competitions).toBe(true)
    expect(result.Merch).toBe(false)
  })

  it('given layers missing some flags, when flags are resolved, then absent flags keep their defaults', () => {
    const result = resolveFlags([{ Competitions: true }])
    expect(result.Merch).toBe(DEFAULT_FLAGS.Merch)
  })

  // #9162: the schema names Competitions. A stale BjjEireCompetitions key is dropped, so competitions stay off.
  it('given a layer that only names BjjEireCompetitions, when flags are resolved, then competitions stay off', () => {
    expect(FEATURE_FLAGS.Competitions.key).toBe('Competitions')
    expect(FEATURE_FLAGS.Competitions.defaultValue).toBe(false)
    ;(window as FlagTestWindow).__BJJEIRE_TEST_FLAG_OVERRIDES__ = {
      BjjEireCompetitions: true,
      Merch: true,
    }
    const layer = readTestOverrides()
    const flags = resolveFlags(layer === undefined ? [] : [layer])
    expect(flags.Competitions).toBe(false)
    expect(flags.Merch).toBe(true)
    expect(layer).not.toHaveProperty('BjjEireCompetitions')
  })
})
