import { readFileSync } from 'node:fs'
import { join } from 'node:path'
import { describe, expect, it } from 'vitest'
import {
  MEMBER_READS,
  MEMBER_SHELL,
  refusesCache,
} from '@/features/member-app/sw-policy'

const source = readFileSync(
  join(import.meta.dirname, '..', '..', '..', '..', 'public', 'member-sw.js'),
  'utf8'
)

describe('member service worker', () => {
  it('given the shell and the member reads, when the worker is read, then it caches those paths', () => {
    for (const path of MEMBER_SHELL) {
      expect(source).toContain(`'${path}'`)
    }
    for (const path of MEMBER_READS) {
      expect(source).toContain(`'${path}'`)
    }
  })

  it('given an admin or staff path, when the cache rule is applied, then it is refused and the worker returns before storing it', () => {
    expect(refusesCache('/admin')).toBe(true)
    expect(refusesCache('/admin/members')).toBe(true)
    expect(refusesCache('/api/v1/booking/admin')).toBe(true)
    expect(refusesCache('/api/v1/staff/admin/login')).toBe(true)
    expect(refusesCache('/api/v1/me/booking')).toBe(false)
    expect(refusesCache('/m/bookings')).toBe(false)
    expect(source).toContain("pathname.includes('/admin')")
    expect(source).toContain('if (refusesCache(pathname))')
    expect(source).not.toContain("'/api/v1/me/check-in'")
  })

  it('given a later release, when the phone opens the shell, then the worker asks the network first and drops the previous cache', () => {
    expect(source).toContain("const CACHE = 'member-app-shell-v2'")
    expect(source).toContain('networkThenCache(request)')
    expect(source).toContain('caches.delete(name)')
    expect(source).not.toContain('cacheThenNetwork')
  })
})
