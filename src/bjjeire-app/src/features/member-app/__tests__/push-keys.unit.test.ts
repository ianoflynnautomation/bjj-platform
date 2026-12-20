import { readFileSync } from 'node:fs'
import { join } from 'node:path'
import { describe, expect, it } from 'vitest'
import { subscriptionKeys } from '@/features/member-app/push-config'

const settings = readFileSync(
  join(import.meta.dirname, '..', 'components', 'notification-settings.tsx'),
  'utf8'
)

describe('push subscription keys', () => {
  it('given the browser subscription, when the phone registers, then the posted keys are the unpadded base64url toJSON already produced', () => {
    const keys = subscriptionKeys({
      toJSON: () => ({ keys: { p256dh: 'p2-_', auth: 'au_' } }),
    })

    expect(keys).toEqual({ p256dh: 'p2-_', auth: 'au_' })
    expect(settings).toContain('subscriptionKeys(subscription)')
    expect(settings).not.toContain('btoa(')
  })

  it('given a subscription with a key missing, when the phone registers, then nothing is posted', () => {
    expect(subscriptionKeys({ toJSON: () => ({}) })).toBeNull()
    expect(
      subscriptionKeys({ toJSON: () => ({ keys: { p256dh: 'p2' } }) })
    ).toBeNull()
  })
})
